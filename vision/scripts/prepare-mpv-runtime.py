#!/usr/bin/env python3
"""Bundle libmpv and its dependencies for the current Vision desktop platform."""

import argparse
import ctypes
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import sys
import tempfile
from urllib.request import urlopen
from zipfile import ZipFile


# mpv.io lists shinchiro as a Windows binary provider. Pin the release and asset digest.
WINDOWS_MPV_TAG = "20261204"
WINDOWS_MPV_COMMIT = "97f1d50712"
WINDOWS_MPV_ASSET = f"mpv-dev-x86_64-{WINDOWS_MPV_TAG}-git-{WINDOWS_MPV_COMMIT}.7z"
WINDOWS_MPV_URL = (
    "https://github.com/shinchiro/mpv-winbuild-cmake/releases/download/"
    f"{WINDOWS_MPV_TAG}/{WINDOWS_MPV_ASSET}"
)
WINDOWS_MPV_SHA256 = "eab23d8f7ccdc68e09c12372338a23fee8e279e6f74ddccc5b449cf2919ad201"
WINDOWS_VULKAN_VERSION = "1.4.328.1"
WINDOWS_VULKAN_URL = (
    f"https://sdk.lunarg.com/sdk/download/{WINDOWS_VULKAN_VERSION}/windows/"
    f"VulkanRT-X64-{WINDOWS_VULKAN_VERSION}-Components.zip"
)
WINDOWS_VULKAN_SHA256 = "293efbb2c11e60429df7770f40e3c5c811a7fa42af81de0cc41e8718ddb2b373"
NOTICE_NAME = re.compile(r"^(?:licen[cs]e|copying|copyright|notice)(?:[._-].*)?$", re.I)


def output(*command):
    return subprocess.check_output(command, text=True).strip()


def download(url, destination):
    with urlopen(url, timeout=120) as response, destination.open("wb") as target:
        shutil.copyfileobj(response, target)


def copy_notices(source, destination):
    for item in source.rglob("*"):
        if item.is_file() and NOTICE_NAME.match(item.name):
            target = destination / item.relative_to(source)
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(item, target)


def windows(destination):
    if platform.machine().lower() not in ("amd64", "x86_64"):
        raise SystemExit("The pinned Windows runtime supports x86_64 only")
    extractor = shutil.which("7z") or shutil.which("7z.exe")
    if not extractor:
        raise SystemExit("7-Zip (7z) is required")
    with tempfile.TemporaryDirectory(prefix="orbit-mpv-") as temporary:
        archive = Path(temporary) / WINDOWS_MPV_ASSET
        download(WINDOWS_MPV_URL, archive)
        if hashlib.sha256(archive.read_bytes()).hexdigest() != WINDOWS_MPV_SHA256:
            raise SystemExit("Windows mpv archive SHA-256 does not match the pinned release")
        extracted = Path(temporary) / "extracted"
        subprocess.run([extractor, "x", str(archive), f"-o{extracted}", "-y"], check=True)
        for source in extracted.rglob("*.dll"):
            shutil.copy2(source, destination / source.name)
        copy_notices(extracted, destination / "licenses" / "archive")
        # libmpv imports the Vulkan loader even when the renderer uses software output.
        vulkan = Path(temporary) / "vulkan.zip"
        subprocess.run(
            ["curl.exe", "--fail", "--location", "--retry", "3", "--output", str(vulkan), WINDOWS_VULKAN_URL],
            check=True,
        )
        if hashlib.sha256(vulkan.read_bytes()).hexdigest() != WINDOWS_VULKAN_SHA256:
            raise SystemExit("Windows Vulkan runtime SHA-256 does not match the pinned release")
        prefix = f"VulkanRT-X64-{WINDOWS_VULKAN_VERSION}-Components"
        with ZipFile(vulkan) as components:
            (destination / "vulkan-1.dll").write_bytes(components.read(f"{prefix}/x64/vulkan-1.dll"))
            licenses = destination / "licenses" / "vulkan"
            licenses.mkdir(parents=True, exist_ok=True)
            (licenses / "VulkanRT-License.txt").write_bytes(components.read(f"{prefix}/VulkanRT-License.txt"))
    if not (destination / "libmpv-2.dll").is_file():
        raise SystemExit("The pinned archive did not contain libmpv-2.dll")
    notices = destination / "licenses" / "mpv"
    notices.mkdir(parents=True, exist_ok=True)
    for name in ("Copyright", "LICENSE.GPL", "LICENSE.LGPL"):
        download(f"https://raw.githubusercontent.com/mpv-player/mpv/{WINDOWS_MPV_COMMIT}/{name}", notices / name)
    return destination / "libmpv-2.dll", {
        "url": WINDOWS_MPV_URL,
        "sha256": WINDOWS_MPV_SHA256,
        "mpv_commit": WINDOWS_MPV_COMMIT,
        "build_recipe": f"https://github.com/shinchiro/mpv-winbuild-cmake/tree/{WINDOWS_MPV_TAG}",
        "vulkan_loader": {"url": WINDOWS_VULKAN_URL, "sha256": WINDOWS_VULKAN_SHA256},
    }


def mac_dependencies(library):
    # The first otool line is the filename; a dylib's first indented line is its own ID.
    lines = output("otool", "-L", str(library)).splitlines()[1:]
    identity = [line.strip() for line in output("otool", "-D", str(library)).splitlines()[1:]]
    return [line.strip().split(" (", 1)[0] for line in lines if line.strip().split(" (", 1)[0] not in identity]


def mac_rpaths(library):
    paths = []
    lines = output("otool", "-l", str(library)).splitlines()
    for index, line in enumerate(lines):
        if line.strip() == "cmd LC_RPATH":
            path = lines[index + 2].strip().removeprefix("path ").split(" (offset ", 1)[0]
            paths.append(path.replace("@loader_path", str(library.parent)))
    return paths


def mac_resolve(name, library, inherited_rpaths):
    if name.startswith(("/usr/lib/", "/System/Library/")):
        return None
    if name.startswith("@loader_path/"):
        return (library.parent / name.removeprefix("@loader_path/")).resolve(strict=True)
    if name.startswith("@rpath/"):
        suffix = name.removeprefix("@rpath/")
        for rpath in mac_rpaths(library) + inherited_rpaths:
            candidate = Path(rpath) / suffix
            if candidate.is_file():
                return candidate.resolve()
        raise SystemExit(f"Cannot resolve {name} required by {library}")
    if name.startswith("@"):
        raise SystemExit(f"Unsupported library reference {name} in {library}")
    return Path(name).resolve(strict=True)


def macos(destination):
    prefix = Path(output("brew", "--prefix", "mpv"))
    library = (prefix / "lib" / "libmpv.2.dylib").resolve(strict=True)
    cellar = Path(output("brew", "--cellar")).resolve()
    pending = [(library, [])]
    names = {library: "libmpv.2.dylib"}
    edges = {}
    kegs = set()
    while pending:
        source, inherited = pending.pop()
        target = destination / names[source]
        shutil.copy2(source, target)
        target.chmod(target.stat().st_mode | 0o200)
        dependencies = []
        rpaths = mac_rpaths(source) + inherited
        for name in mac_dependencies(source):
            resolved = mac_resolve(name, source, inherited)
            if resolved is None:
                continue
            if resolved not in names:
                if resolved.name in names.values():
                    raise SystemExit(f"Two different runtime libraries share a filename: {resolved.name}")
                names[resolved] = resolved.name
                pending.append((resolved, rpaths))
            dependencies.append((name, names[resolved]))
        edges[target] = dependencies
        if source.is_relative_to(cellar):
            relative = source.relative_to(cellar)
            kegs.add(cellar / relative.parts[0] / relative.parts[1])
    for target, dependencies in edges.items():
        subprocess.run(["install_name_tool", "-id", f"@loader_path/{target.name}", str(target)], check=True)
        for original, name in dependencies:
            subprocess.run(["install_name_tool", "-change", original, f"@loader_path/{name}", str(target)], check=True)
        subprocess.run(["codesign", "--force", "--sign", "-", str(target)], check=True)
    packages = []
    for keg in sorted(kegs):
        formula = keg.parent.name
        notices = destination / "licenses" / formula
        copy_notices(keg, notices)
        receipt = keg / "INSTALL_RECEIPT.json"
        if receipt.is_file():
            notices.mkdir(parents=True, exist_ok=True)
            shutil.copy2(receipt, notices / receipt.name)
        recipe = keg / ".brew" / f"{formula}.rb"
        if recipe.is_file():
            notices.mkdir(parents=True, exist_ok=True)
            shutil.copy2(recipe, notices / recipe.name)
        packages.append({"formula": formula, "version": keg.name})
    return destination / "libmpv.2.dylib", {"provider": "Homebrew", "packages": packages}


def linux(destination):
    candidates = [Path(line.strip().split(" => ", 1)[1]) for line in output("ldconfig", "-p").splitlines()
                  if "libmpv.so.2 " in line and " => " in line]
    if not candidates:
        raise SystemExit("libmpv.so.2 is missing; install libmpv-dev and patchelf")
    subprocess.run([sys.executable, str(Path(__file__).with_name("prepare-mpv-linux.py")),
                    str(candidates[0]), str(destination)], check=True)
    packages = set()
    for library in destination.glob("*.so*"):
        matches = output("dpkg-query", "-S", f"*/{library.name}").splitlines()
        for match in matches:
            package = match.rsplit(": ", 1)[0].split(":", 1)[0]
            packages.add(package)
    versions = []
    for package in sorted(packages):
        source = Path("/usr/share/doc") / package
        copyright_file = source / "copyright"
        if copyright_file.is_file():
            target = destination / "licenses" / package / "copyright"
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(copyright_file, target)
        versions.append(output("dpkg-query", "-W", "-f=${Package} ${Version}", package))
    common = Path("/usr/share/common-licenses")
    if common.is_dir():
        shutil.copytree(common, destination / "licenses" / "common-licenses")
    return destination / "libmpv.so.2", {"provider": "Ubuntu", "packages": versions}


def verify(library):
    # Loading the relocated library catches missing or unrewritten dependencies before packaging.
    dll_directory = os.add_dll_directory(str(library.parent)) if os.name == "nt" else None
    try:
        loaded = ctypes.CDLL(str(library))
        loaded.mpv_client_api_version.restype = ctypes.c_ulonglong
        version = loaded.mpv_client_api_version()
        if version >> 16 != 2:
            raise SystemExit(f"Unsupported libmpv client API: {version}")
        return f"{version >> 16}.{version & 0xffff}"
    finally:
        if dll_directory:
            dll_directory.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", required=True, type=Path, help="Empty portable runtime directory")
    args = parser.parse_args()
    destination = args.output.resolve()
    if destination.exists() and any(destination.iterdir()):
        raise SystemExit(f"Choose an empty output directory: {destination}")
    destination.mkdir(parents=True, exist_ok=True)
    system = platform.system()
    providers = {"Windows": windows, "Darwin": macos, "Linux": linux}
    if system not in providers:
        raise SystemExit(f"Unsupported packaging platform: {system}")
    library, source = providers[system](destination)
    metadata = {"platform": system, "architecture": platform.machine(), "client_api": verify(library), "source": source}
    (destination / "runtime-source.json").write_text(json.dumps(metadata, indent=2) + "\n", encoding="utf-8")
    print(f"Prepared {system} {platform.machine()} libmpv runtime in {destination}")


if __name__ == "__main__":
    main()
