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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.cinterop.CArrayPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.windows.AllocConsole
import platform.windows.CloseHandle
import platform.windows.CreateEventW
import platform.windows.CreateFileW
import platform.windows.DWORDVar
import platform.windows.ENABLE_ECHO_INPUT
import platform.windows.ENABLE_LINE_INPUT
import platform.windows.ENABLE_PROCESSED_INPUT
import platform.windows.ENABLE_VIRTUAL_TERMINAL_INPUT
import platform.windows.FILE_SHARE_READ
import platform.windows.FILE_SHARE_WRITE
import platform.windows.FlushConsoleInputBuffer
import platform.windows.FreeConsole
import platform.windows.GENERIC_READ
import platform.windows.GENERIC_WRITE
import platform.windows.GetConsoleMode
import platform.windows.GetStdHandle
import platform.windows.HANDLE
import platform.windows.INPUT_RECORD
import platform.windows.INVALID_HANDLE_VALUE
import platform.windows.KEY_EVENT
import platform.windows.OPEN_EXISTING
import platform.windows.STD_ERROR_HANDLE
import platform.windows.STD_INPUT_HANDLE
import platform.windows.STD_OUTPUT_HANDLE
import platform.windows.SetConsoleMode
import platform.windows.SetStdHandle
import platform.windows.VK_DOWN
import platform.windows.VK_PACKET
import platform.windows.WriteConsoleInputW
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val CONSOLE_INPUT: String = "CONIN$"
private const val CONSOLE_OUTPUT: String = "CONOUT$"
private const val VK_A: Int = 0x41
private const val VK_C: Int = 0x43
private const val CTRL_C: Char = '\u0003'
private const val NO_CHARACTER: Char = '\u0000'
private const val KEY_DOWN: Int = 1
private const val KEY_UP: Int = 0
private const val RECORDS_PER_PRESS: Int = 2
private const val PRESSES_BEFORE_PAIR: Int = 15
private const val HIGH_SURROGATE: Char = '\uD83D'
private const val LOW_SURROGATE: Char = '\uDE00'
private const val FLAGS_OFF_IN_RAW_MODE: Int =
    ENABLE_LINE_INPUT or ENABLE_ECHO_INPUT or ENABLE_PROCESSED_INPUT or ENABLE_VIRTUAL_TERMINAL_INPUT

class RawModesTest : FunSpec({
    context("rawModeOf") {
        test("switches line input, echo, Ctrl+C processing and virtual terminal input off and back on") {
            val (host, raw, restored) = withConsole { input ->
                val original = consoleModeOf(input)
                SetConsoleMode(input, (original or ENABLE_VIRTUAL_TERMINAL_INPUT).convert())
                try {
                    val host = consoleModeOf(input)
                    val saved = rawModeOf(input).shouldNotBeNull()
                    val raw = consoleModeOf(input)
                    restoreMode(handle = input, saved = saved)
                    Triple(host, raw, consoleModeOf(input))
                } finally {
                    SetConsoleMode(input, original.convert())
                }
            }

            host and FLAGS_OFF_IN_RAW_MODE shouldBe FLAGS_OFF_IN_RAW_MODE
            raw and FLAGS_OFF_IN_RAW_MODE shouldBe 0
            restored shouldBe host
        }
    }

    context("readFrom") {
        test("reads keys as a terminal sends them") {
            val typed = withRawConsole { input ->
                writeKeys(handle = input, count = 4) { records ->
                    fillKey(record = records[0], state = KEY_DOWN, virtualKey = VK_A, character = 'a')
                    fillKey(record = records[1], state = KEY_UP, virtualKey = VK_A, character = 'a')
                    fillKey(record = records[2], state = KEY_DOWN, virtualKey = VK_DOWN, character = NO_CHARACTER)
                    fillKey(record = records[3], state = KEY_DOWN, virtualKey = VK_C, character = CTRL_C)
                }
                readFrom(handle = input, timeout = 1.seconds)?.decodeToString()
            }

            typed shouldBe "a\u001B[B\u0003"
        }

        test("keeps a surrogate pair whole when its halves fall into two batches of records") {
            val pairStart = PRESSES_BEFORE_PAIR * RECORDS_PER_PRESS
            val typed = withRawConsole { input ->
                writeKeys(handle = input, count = pairStart + 2 * RECORDS_PER_PRESS) { records ->
                    repeat(PRESSES_BEFORE_PAIR) { press ->
                        fillPress(records = records, at = press * RECORDS_PER_PRESS, virtualKey = VK_A, character = 'a')
                    }
                    fillPress(records = records, at = pairStart, virtualKey = VK_PACKET, character = HIGH_SURROGATE)
                    val lowStart = pairStart + RECORDS_PER_PRESS
                    fillPress(records = records, at = lowStart, virtualKey = VK_PACKET, character = LOW_SURROGATE)
                }
                readFrom(handle = input, timeout = 1.seconds)?.decodeToString()
            }

            typed shouldBe "a".repeat(PRESSES_BEFORE_PAIR) + HIGH_SURROGATE + LOW_SURROGATE
        }

        test("returns nothing when no key is pressed") {
            val idle = withConsole { input ->
                FlushConsoleInputBuffer(input)
                readFrom(handle = input, timeout = 10.milliseconds)
            }

            idle shouldBe null
        }

        test("ends the input when the handle cannot be waited on") {
            readFrom(handle = null, timeout = 10.milliseconds)?.toList() shouldBe emptyList()
        }

        test("ends the input when the handle is signalled but is no console") {
            val ended = withSignalledEvent { event -> readFrom(handle = event, timeout = 10.milliseconds)?.toList() }

            ended shouldBe emptyList()
        }
    }

    context("windowSizeOf") {
        test("reports the window of the console") {
            val size = withConsole { windowSizeOf(GetStdHandle(STD_OUTPUT_HANDLE)) }

            val columns = size?.columns ?: 0
            val rows = size?.rows ?: 0

            (columns >= 1) shouldBe true
            (rows >= 1) shouldBe true
        }
    }
})

private fun consoleModeOf(handle: HANDLE?): Int = memScoped {
    val mode = alloc<DWORDVar>()
    GetConsoleMode(handle, mode.ptr) shouldNotBe 0
    mode.value.toInt()
}

private fun writeKeys(handle: HANDLE?, count: Int, fill: (records: CArrayPointer<INPUT_RECORD>) -> Unit) {
    memScoped {
        val records = allocArray<INPUT_RECORD>(count)
        fill(records)
        val written = alloc<DWORDVar>()
        WriteConsoleInputW(handle, records, count.convert(), written.ptr) shouldNotBe 0
        written.value.toInt() shouldBe count
    }
}

private fun fillPress(records: CArrayPointer<INPUT_RECORD>, at: Int, virtualKey: Int, character: Char) {
    fillKey(record = records[at], state = KEY_DOWN, virtualKey = virtualKey, character = character)
    fillKey(record = records[at + 1], state = KEY_UP, virtualKey = virtualKey, character = character)
}

private fun fillKey(record: INPUT_RECORD, state: Int, virtualKey: Int, character: Char) {
    record.EventType = KEY_EVENT.convert()
    val event = record.Event.KeyEvent
    event.bKeyDown = state
    event.wRepeatCount = 1u
    event.wVirtualKeyCode = virtualKey.convert()
    event.wVirtualScanCode = 0u
    event.uChar.UnicodeChar = character.code.convert()
    event.dwControlKeyState = 0u
}

private fun <T> withRawConsole(block: (input: HANDLE?) -> T): T = withConsole { input ->
    FlushConsoleInputBuffer(input)
    val saved = rawModeOf(input).shouldNotBeNull()
    try {
        block(input)
    } finally {
        restoreMode(handle = input, saved = saved)
    }
}

private fun <T> withConsole(block: (input: HANDLE?) -> T): T {
    val standardHandles = listOf(STD_INPUT_HANDLE, STD_OUTPUT_HANDLE, STD_ERROR_HANDLE)
    val savedHandles = standardHandles.map { id -> id to GetStdHandle(id) }
    val isOwnConsole = AllocConsole() != 0
    val input = openConsole(CONSOLE_INPUT)
    val output = openConsole(CONSOLE_OUTPUT)
    try {
        input shouldNotBe INVALID_HANDLE_VALUE
        output shouldNotBe INVALID_HANDLE_VALUE
        SetStdHandle(STD_INPUT_HANDLE, input)
        SetStdHandle(STD_OUTPUT_HANDLE, output)
        return block(input)
    } finally {
        savedHandles.forEach { (id, handle) -> SetStdHandle(id, handle) }
        CloseHandle(output)
        CloseHandle(input)
        if (isOwnConsole) FreeConsole()
    }
}

private fun <T> withSignalledEvent(block: (event: HANDLE?) -> T): T {
    val event = CreateEventW(lpEventAttributes = null, bManualReset = 1, bInitialState = 1, lpName = null)
    try {
        event.shouldNotBeNull()
        return block(event)
    } finally {
        CloseHandle(event)
    }
}

private fun openConsole(name: String): HANDLE? = CreateFileW(
    lpFileName = name,
    dwDesiredAccess = GENERIC_READ.convert<UInt>() or GENERIC_WRITE.convert(),
    dwShareMode = (FILE_SHARE_READ or FILE_SHARE_WRITE).convert(),
    lpSecurityAttributes = null,
    dwCreationDisposition = OPEN_EXISTING.convert(),
    dwFlagsAndAttributes = 0u,
    hTemplateFile = null,
)
