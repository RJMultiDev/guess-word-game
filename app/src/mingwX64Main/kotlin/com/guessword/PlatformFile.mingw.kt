@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.guessword

import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.wcstr
import platform.posix._wfopen
import platform.posix.fclose
import platform.posix.fread
import platform.posix.memset
import platform.windows.GetActiveWindow
import platform.windows.GetOpenFileNameW
import platform.windows.OFN_EXPLORER
import platform.windows.OFN_FILEMUSTEXIST
import platform.windows.OFN_NOCHANGEDIR
import platform.windows.OFN_PATHMUSTEXIST
import platform.windows.OPENFILENAMEW
import platform.windows.WCHARVar

actual fun pickCsvFilePath(): String? = memScoped {
    val capacity = 32_768
    val selection = allocArray<WCHARVar>(capacity)
    memset(selection, 0, (capacity * sizeOf<WCHARVar>()).toULong())

    val dialog = alloc<OPENFILENAMEW>()
    memset(dialog.ptr, 0, sizeOf<OPENFILENAMEW>().toULong())
    dialog.lStructSize = sizeOf<OPENFILENAMEW>().toUInt()
    dialog.hwndOwner = GetActiveWindow()
    dialog.lpstrTitle = "选择词库 CSV".wcstr.ptr
    dialog.lpstrFilter = "CSV files\u0000*.csv\u0000All files\u0000*.*\u0000".wcstr.ptr
    dialog.nFilterIndex = 1u
    dialog.lpstrFile = selection
    dialog.nMaxFile = capacity.toUInt()
    dialog.Flags = (OFN_EXPLORER or OFN_NOCHANGEDIR or OFN_PATHMUSTEXIST or OFN_FILEMUSTEXIST).toUInt()

    val ok = GetOpenFileNameW(dialog.ptr)
    if (ok == 0) null else selection.toKString().trim().ifEmpty { null }
}

actual fun readTextFile(path: String): Result<String> = memScoped {
    val cleanPath = path.trim()
    if (cleanPath.isEmpty()) {
        return@memScoped Result.failure(IllegalArgumentException("文件路径为空"))
    }
    val file = _wfopen(cleanPath.wcstr.ptr, "rb".wcstr.ptr)
        ?: return@memScoped Result.failure(IllegalArgumentException("无法打开文件：$cleanPath"))
    try {
        val chunk = ByteArray(8192)
        val result = mutableListOf<Byte>()
        while (true) {
            val read = fread(chunk.refTo(0), 1u, chunk.size.toULong(), file).toInt()
            if (read <= 0) break
            for (i in 0 until read) {
                result.add(chunk[i])
            }
        }
        Result.success(result.toByteArray().decodeToString())
    } catch (e: Throwable) {
        Result.failure(e)
    } finally {
        fclose(file)
    }
}
