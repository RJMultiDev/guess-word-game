@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.guessword

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.refTo
import kotlinx.cinterop.toKString
import platform.posix.fclose
import platform.posix.fgets
import platform.posix.fopen
import platform.posix.fread
import platform.posix.pclose
import platform.posix.popen

actual fun pickCsvFilePath(): String? {
    val zenityCmd = "zenity --file-selection --title='选择词库 CSV' --file-filter='CSV 文件 (*.csv) | *.csv' --file-filter='所有文件 | *' 2>/dev/null"
    val fromZenity = runCommandForLine(zenityCmd)
    if (fromZenity != null) return fromZenity

    val kdialogCmd = "kdialog --getopenfilename . '*.csv|CSV files' 2>/dev/null"
    return runCommandForLine(kdialogCmd)
}

private fun runCommandForLine(command: String): String? {
    val pipe = popen(command, "r") ?: return null
    return try {
        val output = StringBuilder()
        memScoped {
            val bufferSize = 4096
            val buffer = allocArray<ByteVar>(bufferSize)
            while (fgets(buffer, bufferSize, pipe) != null) {
                output.append(buffer.toKString())
            }
        }
        val path = output.toString().lineSequence().firstOrNull()?.trim().orEmpty()
        path.ifEmpty { null }
    } finally {
        pclose(pipe)
    }
}

actual fun readTextFile(path: String): Result<String> {
    val cleanPath = path.trim()
    if (cleanPath.isEmpty()) {
        return Result.failure(IllegalArgumentException("文件路径为空"))
    }
    val file = fopen(cleanPath, "rb")
        ?: return Result.failure(IllegalArgumentException("无法打开文件：$cleanPath"))
    return try {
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
