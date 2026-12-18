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

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.windows.CONSOLE_SCREEN_BUFFER_INFO
import platform.windows.DWORDVar
import platform.windows.ENABLE_ECHO_INPUT
import platform.windows.ENABLE_LINE_INPUT
import platform.windows.ENABLE_PROCESSED_INPUT
import platform.windows.ENABLE_VIRTUAL_TERMINAL_INPUT
import platform.windows.GetConsoleMode
import platform.windows.GetConsoleScreenBufferInfo
import platform.windows.GetNumberOfConsoleInputEvents
import platform.windows.GetStdHandle
import platform.windows.HANDLE
import platform.windows.INPUT_RECORD
import platform.windows.KEY_EVENT
import platform.windows.ReadConsoleInputW
import platform.windows.STD_INPUT_HANDLE
import platform.windows.STD_OUTPUT_HANDLE
import platform.windows.SetConsoleMode
import platform.windows.WAIT_FAILED
import platform.windows.WAIT_OBJECT_0
import platform.windows.WaitForSingleObject
import kotlin.time.Duration

private const val RECORD_COUNT: Int = 32
private const val MODE_SIZE: Int = 4
private const val PAIR_COMPLETION_RECORDS: Int = 4
private const val FLAGS_OFF_IN_RAW_MODE: Int =
    ENABLE_LINE_INPUT or ENABLE_ECHO_INPUT or ENABLE_PROCESSED_INPUT or ENABLE_VIRTUAL_TERMINAL_INPUT

internal actual fun enterStandardRawMode(): ByteArray? = rawModeOf(GetStdHandle(STD_INPUT_HANDLE))

internal actual fun leaveStandardRawMode(saved: ByteArray) {
    restoreMode(handle = GetStdHandle(STD_INPUT_HANDLE), saved = saved)
}

internal actual fun readStandardInput(timeout: Duration): ByteArray? =
    readFrom(handle = GetStdHandle(STD_INPUT_HANDLE), timeout = timeout)

internal actual fun standardWindowSize(): WindowSize? = windowSizeOf(GetStdHandle(STD_OUTPUT_HANDLE))

internal fun rawModeOf(handle: HANDLE?): ByteArray? = memScoped {
    val mode = alloc<DWORDVar>()
    if (GetConsoleMode(handle, mode.ptr) == 0) return null
    val saved = mode.value
    val isRaw = SetConsoleMode(handle, saved and FLAGS_OFF_IN_RAW_MODE.convert<UInt>().inv()) != 0
    modeBytes(saved).takeIf { isRaw }
}

internal fun restoreMode(handle: HANDLE?, saved: ByteArray) {
    if (saved.size != MODE_SIZE) return
    SetConsoleMode(handle, modeOf(saved))
}

internal fun readFrom(handle: HANDLE?, timeout: Duration): ByteArray? {
    val milliseconds = timeout.inWholeMilliseconds.coerceIn(minimumValue = 0, maximumValue = Int.MAX_VALUE.toLong())
    val waited = WaitForSingleObject(handle, milliseconds.convert())
    if (waited != WAIT_OBJECT_0) return ByteArray(0).takeIf { waited == WAIT_FAILED }
    val keys = readKeys(handle = handle, limit = RECORD_COUNT)
    val text = keys?.let { read -> withCompletedPair(handle = handle, text = read, records = PAIR_COMPLETION_RECORDS) }
    return inputOf(text)
}

internal fun windowSizeOf(handle: HANDLE?): WindowSize? = memScoped {
    val info = alloc<CONSOLE_SCREEN_BUFFER_INFO>()
    val isKnown = GetConsoleScreenBufferInfo(handle, info.ptr) != 0
    val window = info.srWindow
    WindowSize(columns = window.Right - window.Left + 1, rows = window.Bottom - window.Top + 1).takeIf { isKnown }
}

private fun readKeys(handle: HANDLE?, limit: Int): String? = memScoped {
    val records = allocArray<INPUT_RECORD>(limit)
    val count = alloc<DWORDVar> { value = 0u }
    val isRead = ReadConsoleInputW(handle, records, limit.convert(), count.ptr) != 0
    val readCount = count.value.toInt().takeIf { isRead } ?: 0
    val text = List(readCount) { index -> keyText(records[index]) }.joinToString(separator = "")
    text.takeIf { isRead }
}

private tailrec fun withCompletedPair(handle: HANDLE?, text: String, records: Int): String {
    val isSplit = text.lastOrNull()?.isHighSurrogate() == true
    if (!isSplit || records == 0 || !hasPendingInput(handle)) return text
    val next = readKeys(handle = handle, limit = 1).orEmpty()
    return withCompletedPair(handle = handle, text = text + next, records = records - 1)
}

private fun hasPendingInput(handle: HANDLE?): Boolean = memScoped {
    val pending = alloc<DWORDVar> { value = 0u }
    GetNumberOfConsoleInputEvents(handle, pending.ptr) != 0 && pending.value > 0u
}

private fun inputOf(text: String?): ByteArray? {
    if (text == null) return ByteArray(0)
    return text.encodeToByteArray().takeIf { text.isNotEmpty() }
}

private fun keyText(record: INPUT_RECORD): String {
    if (record.EventType.toInt() != KEY_EVENT) return ""
    val key = record.Event.KeyEvent
    return consoleKeyText(
        isKeyDown = key.bKeyDown != 0,
        repeatCount = key.wRepeatCount.toInt(),
        virtualKey = key.wVirtualKeyCode.toInt(),
        character = Char(key.uChar.UnicodeChar),
    )
}

private fun modeBytes(mode: UInt): ByteArray = ByteArray(MODE_SIZE) { index ->
    (mode shr index * Byte.SIZE_BITS).toByte()
}

private fun modeOf(saved: ByteArray): UInt = saved.foldIndexed(0u) { index, mode, byte ->
    mode or (byte.toUByte().toUInt() shl index * Byte.SIZE_BITS)
}
