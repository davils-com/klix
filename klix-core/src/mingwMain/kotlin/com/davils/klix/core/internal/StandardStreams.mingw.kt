/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
@file:OptIn(ExperimentalForeignApi::class)

package com.davils.klix.core.internal

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.cinterop.wcstr
import platform.posix.FILE
import platform.posix.fflush
import platform.posix.stderr
import platform.posix.stdout
import platform.windows.DWORDVar
import platform.windows.ENABLE_VIRTUAL_TERMINAL_PROCESSING
import platform.windows.GetConsoleMode
import platform.windows.GetStdHandle
import platform.windows.HANDLE
import platform.windows.STD_ERROR_HANDLE
import platform.windows.STD_OUTPUT_HANDLE
import platform.windows.SetConsoleMode
import platform.windows.WriteConsoleW

internal actual fun writeStandardOutput(text: String) {
    writeStandard(handle = GetStdHandle(STD_OUTPUT_HANDLE), stream = stdout, text = text)
}

internal actual fun writeStandardError(text: String) {
    writeStandard(handle = GetStdHandle(STD_ERROR_HANDLE), stream = stderr, text = text)
}

internal actual fun enableStyles(): Boolean {
    val isOutputStyled = enableVirtualTerminal(handle = GetStdHandle(STD_OUTPUT_HANDLE))
    return isOutputStyled && enableVirtualTerminal(handle = GetStdHandle(STD_ERROR_HANDLE))
}

internal fun enableVirtualTerminal(handle: HANDLE?): Boolean = memScoped {
    val mode = alloc<DWORDVar>()
    val isConsole = GetConsoleMode(handle, mode.ptr) != 0
    isConsole && SetConsoleMode(handle, mode.value or ENABLE_VIRTUAL_TERMINAL_PROCESSING.convert()) != 0
}

internal fun writeConsole(handle: HANDLE?, text: String): Boolean {
    if (!isConsole(handle)) return false
    return WriteConsoleW(handle, text.wcstr, text.length.convert(), null, null) != 0
}

private fun writeStandard(handle: HANDLE?, stream: CPointer<FILE>?, text: String) {
    fflush(stream)
    if (writeConsole(handle = handle, text = text)) return
    writeBytes(stream = stream, text = text)
}

private fun isConsole(handle: HANDLE?): Boolean = memScoped {
    val mode = alloc<DWORDVar>()
    GetConsoleMode(handle, mode.ptr) != 0
}
