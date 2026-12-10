# Orbit Vision 的 Windows 原生试跑

试跑模块 `:vision-windows-native` 用 Kotlin/Native `mingwX64` 编译 EXE，通过 Win32 宿主显示 Compose Material 3。当前入口通过 WinHTTP 加载热门、分页和视频详情，并可请求访客可用的视频流，在内置 mpv 的独立窗口播放。启用 `-Porbit.windowsNative=true` 时，Gradle 才会加载此模块及固定提交的 `cmp-win-native` composite build。现有 Wear、Vision Android 和 Desktop JVM 发布流程继续使用各自的构建任务。

## 在 Windows x64 构建

准备 JDK 21、PowerShell 7、CMake 3.21+、Visual Studio Build Tools（Windows SDK、MSVC x64 和 ClangCL）、Python 和 7-Zip。从仓库根目录执行。

```powershell
git config core.longpaths true
git -c core.longpaths=true submodule update --init -- cmp-win-native
./cmp-win-native/tools/prepare-runtime.ps1
./gradlew.bat '-Porbit.windowsNative=true' :vision-windows-native:linkReleaseExecutableMingwX64

$runtime = 'build/cmp-win-native/Release'
$bin = 'vision-windows-native/build/bin/mingwX64/releaseExecutable'
Copy-Item "$runtime/CmpWinSkiko.dll", "$runtime/icudtl.dat" $bin
$env:Path = "$env:ProgramFiles\7-Zip;$env:Path"
python vision/scripts/prepare-mpv-runtime.py --output "$bin/mpv"
& "$bin/OrbitVisionNative.exe"
```

准备脚本默认下载并校验 JetBrains 的 [Skia m150 Windows x64 Release ZIP](https://github.com/JetBrains/skia/releases/tag/m150-a3f509bf52)，然后用 ClangCL 编译 Skiko C ABI 桥接层。已经下载官方归档时，可用 `-SkiaArchive <路径>` 复用。分发试跑版时，将 EXE、`CmpWinSkiko.dll`、`icudtl.dat` 和 `mpv/` 放在同一目录。若已生成同版 `mpv/`，可直接复用。运行时不需要 JVM。

## 接入完整 Vision 的顺序

1. 在 GitHub Actions 手动运行 **Verify Vision Windows Native**。它会在 Windows x64 上链接 EXE、检查窗口能打开并正常关闭，再上传包含 EXE、桥接 DLL、ICU 数据和 mpv 的便携包。下载后可手动检查中文显示、窗口输入、DPI 缩放和实际视频播放。
2. `core` 已有 `mingwX64` 变体和访客热门、视频详情、播放地址查询。继续迁移依赖 OkHttp、Gson、Jsoup 的其余接口和会话逻辑。
3. 将不依赖平台 API 的 Vision 界面从 `jvmAndAndroidMain` 迁到共享源码。逐项验证导航、生命周期、Compose Resources 和图片加载的 Windows 支持，为 Coil 的 OkHttp 网络接入补原生实现，再迁移二维码登录、会话持久化和完整导航。
4. 把现有 libmpv 的独立播放窗口接入 Vision 播放界面，补齐 DASH 音画、清晰度、弹幕和进度同步，验证 Windows 硬解。VLC 需要独立的原生 DLL 适配。
