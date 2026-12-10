@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.qx.orbit.bili.vision.windows

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.cstr
import kotlinx.cinterop.get
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import platform.windows.FreeLibrary
import platform.windows.GetModuleFileNameW
import platform.windows.GetProcAddress
import platform.windows.HMODULE
import platform.windows.LOAD_LIBRARY_SEARCH_DEFAULT_DIRS
import platform.windows.LOAD_LIBRARY_SEARCH_DLL_LOAD_DIR
import platform.windows.LoadLibraryExW
import platform.windows.WCHARVar

private typealias MpvCreate = CFunction<() -> COpaquePointer?>
private typealias MpvInitialize = CFunction<(COpaquePointer) -> Int>
private typealias MpvDestroy = CFunction<(COpaquePointer) -> Unit>
private typealias MpvOption = CFunction<(COpaquePointer, CPointer<ByteVar>, CPointer<ByteVar>) -> Int>
private typealias MpvCommand = CFunction<(COpaquePointer, CPointer<CPointerVar<ByteVar>>) -> Int>
private typealias MpvWaitEvent = CFunction<(COpaquePointer, Double) -> COpaquePointer?>

internal class WindowsMpv private constructor(private val library: HMODULE) : AutoCloseable {
    private val initialize = symbol<MpvInitialize>("mpv_initialize")
    private val destroy = symbol<MpvDestroy>("mpv_terminate_destroy")
    private val option = symbol<MpvOption>("mpv_set_option_string")
    private val command = symbol<MpvCommand>("mpv_command")
    private val waitEvent = symbol<MpvWaitEvent>("mpv_wait_event")
    private val handle = checkNotNull(symbol<MpvCreate>("mpv_create")()) { "无法创建 mpv 播放器" }

    fun play(urls: List<String>) {
        setOption("config", "no")
        setOption("ytdl", "no")
        setOption("load-scripts", "no")
        setOption("force-window", "yes")
        setOption("input-default-bindings", "yes")
        setOption("osc", "yes")
        setOption("hwdec", "auto")
        setOption("referrer", "https://www.bilibili.com/")
        setOption("user-agent", "Mozilla/5.0 Chrome/131.0.0.0 Safari/537.36")
        check(initialize(handle) >= 0) { "无法初始化 mpv 播放器" }
        for ((index, url) in urls.withIndex()) {
            val arguments = listOf("loadfile", url, if (index == 0) "replace" else "append")
            memScoped {
                val nativeArguments = allocArray<CPointerVar<ByteVar>>(arguments.size + 1)
                arguments.forEachIndexed { i, argument -> nativeArguments[i] = argument.cstr.getPointer(this) }
                nativeArguments[arguments.size] = null
                check(command(handle, nativeArguments) >= 0) { "mpv 无法加载这个视频" }
            }
        }
    }

    fun hasShutdown(): Boolean {
        while (true) {
            // mpv_event starts with mpv_event_id. NONE marks an empty queue.
            when (waitEvent(handle, 0.0)?.reinterpret<IntVar>()?.pointed?.value) {
                null, 0 -> return false
                1 -> return true
            }
        }
    }

    override fun close() {
        destroy(handle)
        FreeLibrary(library)
    }

    private fun setOption(name: String, value: String) = memScoped {
        check(option(handle, name.cstr.getPointer(this), value.cstr.getPointer(this)) >= 0) {
            "mpv 无法设置 $name"
        }
    }

    private fun <T : CFunction<*>> symbol(name: String): CPointer<T> =
        checkNotNull(GetProcAddress(library, name)) { "内置 mpv 缺少 $name" }.reinterpret()

    companion object {
        fun open(): WindowsMpv {
            val path = memScoped {
                val buffer = allocArray<WCHARVar>(32_768)
                val count = GetModuleFileNameW(null, buffer, 32_768u)
                check(count in 1u..<32_768u) { "无法找到 Orbit Vision 安装目录" }
                buffer.toKString().substringBeforeLast('\\') + "\\mpv\\libmpv-2.dll"
            }
            val library = checkNotNull(
                LoadLibraryExW(path, null, (LOAD_LIBRARY_SEARCH_DLL_LOAD_DIR or LOAD_LIBRARY_SEARCH_DEFAULT_DIRS).toUInt()),
            ) { "无法加载内置 libmpv-2.dll" }
            return try {
                WindowsMpv(library)
            } catch (error: Exception) {
                FreeLibrary(library)
                throw error
            }
        }
    }
}
