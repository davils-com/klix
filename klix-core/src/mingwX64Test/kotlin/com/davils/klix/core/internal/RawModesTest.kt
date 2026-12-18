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
import io.kotest.matchers.shouldBe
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
import platform.windows.CreateFileW
import platform.windows.DWORDVar
import platform.windows.ENABLE_ECHO_INPUT
import platform.windows.ENABLE_LINE_INPUT
import platform.windows.ENABLE_PROCESSED_INPUT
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
import platform.windows.KEY_EVENT
import platform.windows.OPEN_EXISTING
import platform.windows.STD_ERROR_HANDLE
import platform.windows.STD_INPUT_HANDLE
import platform.windows.STD_OUTPUT_HANDLE
import platform.windows.SetStdHandle
import platform.windows.VK_DOWN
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

class RawModesTest : FunSpec({
    context("rawModeOf") {
        test("switches line input, echo and Ctrl+C processing off and back on") {
            val (original, raw, restored) = withConsole { input ->
                val original = consoleModeOf(input)
                val saved = rawModeOf(input) ?: ByteArray(0)
                val raw = consoleModeOf(input)
                restoreMode(handle = input, saved = saved)
                Triple(original, raw, consoleModeOf(input))
            }

            raw and (ENABLE_LINE_INPUT or ENABLE_ECHO_INPUT or ENABLE_PROCESSED_INPUT) shouldBe 0
            restored shouldBe original
        }
    }

    context("readFrom") {
        test("reads keys as a terminal sends them") {
            val typed = withConsole { input ->
                FlushConsoleInputBuffer(input)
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

        test("returns nothing when no key is pressed") {
            val idle = withConsole { input ->
                FlushConsoleInputBuffer(input)
                readFrom(handle = input, timeout = 10.milliseconds)
            }

            idle shouldBe null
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
    GetConsoleMode(handle, mode.ptr)
    mode.value.toInt()
}

private fun writeKeys(handle: HANDLE?, count: Int, fill: (records: CArrayPointer<INPUT_RECORD>) -> Unit) {
    memScoped {
        val records = allocArray<INPUT_RECORD>(count)
        fill(records)
        val written = alloc<DWORDVar>()
        WriteConsoleInputW(handle, records, count.convert(), written.ptr)
    }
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

private fun <T> withConsole(block: (input: HANDLE?) -> T): T {
    val standardHandles = listOf(STD_INPUT_HANDLE, STD_OUTPUT_HANDLE, STD_ERROR_HANDLE)
    val savedHandles = standardHandles.map { id -> id to GetStdHandle(id) }
    val isOwnConsole = AllocConsole() != 0
    val input = openConsole(CONSOLE_INPUT)
    val output = openConsole(CONSOLE_OUTPUT)
    SetStdHandle(STD_INPUT_HANDLE, input)
    SetStdHandle(STD_OUTPUT_HANDLE, output)
    try {
        return block(input)
    } finally {
        savedHandles.forEach { (id, handle) -> SetStdHandle(id, handle) }
        CloseHandle(output)
        CloseHandle(input)
        if (isOwnConsole) FreeConsole()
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
