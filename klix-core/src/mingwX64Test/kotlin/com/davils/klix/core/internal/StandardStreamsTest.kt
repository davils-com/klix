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
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.cValue
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.windows.AllocConsole
import platform.windows.CONSOLE_TEXTMODE_BUFFER
import platform.windows.COORD
import platform.windows.CloseHandle
import platform.windows.CreateConsoleScreenBuffer
import platform.windows.CreatePipe
import platform.windows.DWORDVar
import platform.windows.ENABLE_VIRTUAL_TERMINAL_PROCESSING
import platform.windows.FOREGROUND_BLUE
import platform.windows.FOREGROUND_GREEN
import platform.windows.FOREGROUND_RED
import platform.windows.FreeConsole
import platform.windows.GENERIC_READ
import platform.windows.GENERIC_WRITE
import platform.windows.GetConsoleMode
import platform.windows.GetStdHandle
import platform.windows.HANDLE
import platform.windows.HANDLEVar
import platform.windows.ReadConsoleOutputAttribute
import platform.windows.ReadConsoleOutputCharacterW
import platform.windows.STD_ERROR_HANDLE
import platform.windows.STD_INPUT_HANDLE
import platform.windows.STD_OUTPUT_HANDLE
import platform.windows.SetStdHandle
import platform.windows.WCHARVar
import platform.windows.WORDVar

private const val TEXT_BEYOND_ASCII: String = "Grüße, Ωμέγα ✓"
private const val MARK: String = "X"
private const val RED_MARK: String = "\u001B[31m$MARK"

class StandardStreamsTest : FunSpec({
    context("writeConsole") {
        test("writes text beyond ASCII to a console as it is") {
            val shown = withConsoleScreenBuffer { buffer ->
                val isWritten = writeConsole(handle = buffer, text = TEXT_BEYOND_ASCII)
                isWritten shouldBe true
                readConsole(handle = buffer, length = TEXT_BEYOND_ASCII.length)
            }

            shown shouldBe TEXT_BEYOND_ASCII
        }

        test("leaves a handle that is no console to the bytes of the C library") {
            val isWritten = withPipe { pipe -> writeConsole(handle = pipe, text = TEXT_BEYOND_ASCII) }

            isWritten shouldBe false
        }
    }

    context("enableVirtualTerminal") {
        test("switches on virtual terminal processing on a console") {
            val shown = withConsoleScreenBuffer { buffer ->
                enableVirtualTerminal(handle = buffer) shouldBe true
                hasVirtualTerminal(handle = buffer) shouldBe true
                writeConsole(handle = buffer, text = RED_MARK) shouldBe true
                readConsole(handle = buffer, length = MARK.length) to readColour(handle = buffer)
            }

            shown shouldBe (MARK to FOREGROUND_RED)
        }

        test("leaves a pipe alone") {
            withPipe { pipe -> enableVirtualTerminal(handle = pipe) } shouldBe false
        }
    }
})

private fun hasVirtualTerminal(handle: HANDLE?): Boolean = memScoped {
    val mode = alloc<DWORDVar>()
    GetConsoleMode(handle, mode.ptr)
    mode.value.toInt() and ENABLE_VIRTUAL_TERMINAL_PROCESSING == ENABLE_VIRTUAL_TERMINAL_PROCESSING
}

private fun readColour(handle: HANDLE?): Int = memScoped {
    val attribute = alloc<WORDVar>()
    val read = alloc<DWORDVar>()
    val origin = cValue<COORD> {
        X = 0
        Y = 0
    }
    ReadConsoleOutputAttribute(
        hConsoleOutput = handle,
        lpAttribute = attribute.ptr,
        nLength = 1u,
        dwReadCoord = origin,
        lpNumberOfAttrsRead = read.ptr,
    )
    attribute.value.toInt() and (FOREGROUND_RED or FOREGROUND_GREEN or FOREGROUND_BLUE)
}

private fun <T> withConsoleScreenBuffer(block: (HANDLE?) -> T): T {
    val standardHandles = listOf(STD_INPUT_HANDLE, STD_OUTPUT_HANDLE, STD_ERROR_HANDLE)
    val savedHandles = standardHandles.map { id -> id to GetStdHandle(id) }
    val isOwnConsole = AllocConsole() != 0
    savedHandles.forEach { (id, handle) -> SetStdHandle(id, handle) }
    val buffer = CreateConsoleScreenBuffer(
        dwDesiredAccess = GENERIC_READ.convert<UInt>() or GENERIC_WRITE.convert(),
        dwShareMode = 0u,
        lpSecurityAttributes = null,
        dwFlags = CONSOLE_TEXTMODE_BUFFER.convert(),
        lpScreenBufferData = null,
    )
    try {
        return block(buffer)
    } finally {
        CloseHandle(buffer)
        if (isOwnConsole) FreeConsole()
    }
}

private fun readConsole(handle: HANDLE?, length: Int): String = memScoped {
    val characters = allocArray<WCHARVar>(length)
    val read = alloc<DWORDVar>()
    val origin = cValue<COORD> {
        X = 0
        Y = 0
    }
    ReadConsoleOutputCharacterW(
        hConsoleOutput = handle,
        lpCharacter = characters,
        nLength = length.convert(),
        dwReadCoord = origin,
        lpNumberOfCharsRead = read.ptr,
    )
    CharArray(read.value.toInt()) { index -> Char(characters[index]) }.concatToString()
}

private fun <T> withPipe(block: (HANDLE?) -> T): T = memScoped {
    val readEnd = alloc<HANDLEVar>()
    val writeEnd = alloc<HANDLEVar>()
    CreatePipe(hReadPipe = readEnd.ptr, hWritePipe = writeEnd.ptr, lpPipeAttributes = null, nSize = 0u)
    try {
        block(writeEnd.value)
    } finally {
        CloseHandle(readEnd.value)
        CloseHandle(writeEnd.value)
    }
}
