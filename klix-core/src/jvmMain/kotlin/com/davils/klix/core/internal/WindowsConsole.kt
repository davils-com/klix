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
package com.davils.klix.core.internal

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_CHAR
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_SHORT
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration

private const val END_OF_INPUT: String = "\u0004"
private const val FAILED: Long = 0
private const val STD_INPUT_HANDLE: Int = -10
private const val STD_OUTPUT_HANDLE: Int = -11
private const val STD_ERROR_HANDLE: Int = -12
private const val ENABLE_PROCESSED_INPUT: Int = 0x1
private const val ENABLE_LINE_INPUT: Int = 0x2
private const val ENABLE_ECHO_INPUT: Int = 0x4
private const val ENABLE_VIRTUAL_TERMINAL_INPUT: Int = 0x200
private const val ENABLE_VIRTUAL_TERMINAL_PROCESSING: Int = 0x4
private const val FLAGS_OFF_IN_RAW_MODE: Int =
    ENABLE_PROCESSED_INPUT or ENABLE_LINE_INPUT or ENABLE_ECHO_INPUT or ENABLE_VIRTUAL_TERMINAL_INPUT
private const val WAIT_OBJECT_0: Long = 0
private const val WAIT_FAILED: Long = -1
private const val KEY_EVENT: Int = 1
private const val RECORD_COUNT: Int = 32
private const val PAIR_COMPLETION_RECORDS: Int = 4
private const val RECORD_SIZE: Long = 20
private const val RECORD_ALIGNMENT: Long = 4
private const val KEY_DOWN_OFFSET: Long = 4
private const val REPEAT_COUNT_OFFSET: Long = 8
private const val VIRTUAL_KEY_OFFSET: Long = 10
private const val CHARACTER_OFFSET: Long = 14
private const val SHORT_MASK: Int = 0xFFFF
private const val SCREEN_BUFFER_INFO_SIZE: Long = 22
private const val SCREEN_BUFFER_INFO_ALIGNMENT: Long = 2
private const val WINDOW_LEFT_OFFSET: Long = 10
private const val WINDOW_TOP_OFFSET: Long = 12
private const val WINDOW_RIGHT_OFFSET: Long = 14
private const val WINDOW_BOTTOM_OFFSET: Long = 16

private val getStdHandle: ForeignFunction =
    ForeignFunction(name = "GetStdHandle", descriptor = FunctionDescriptor.of(ADDRESS, JAVA_INT))
private val getConsoleMode: ForeignFunction =
    ForeignFunction(name = "GetConsoleMode", descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS))
private val setConsoleMode: ForeignFunction =
    ForeignFunction(name = "SetConsoleMode", descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT))
private val waitForSingleObject: ForeignFunction =
    ForeignFunction(name = "WaitForSingleObject", descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT))
private val readConsoleInput: ForeignFunction = ForeignFunction(
    name = "ReadConsoleInputW",
    descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, ADDRESS),
)
private val getNumberOfConsoleInputEvents: ForeignFunction = ForeignFunction(
    name = "GetNumberOfConsoleInputEvents",
    descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS),
)
private val getConsoleScreenBufferInfo: ForeignFunction = ForeignFunction(
    name = "GetConsoleScreenBufferInfo",
    descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS),
)

internal class WindowsConsole(
    private val functions: ForeignFunctions,
    private val input: MemorySegment,
    private val outputs: List<MemorySegment>,
) : Console {
    private val savedMode: AtomicReference<Int?> = AtomicReference(null)

    override val hasInput: Boolean = true

    override fun enableVirtualTerminal(): Boolean = outputs.all(::enableVirtualTerminalOf)

    override fun enterRawMode(): Boolean {
        val saved = modeOf(input) ?: return false
        val isRaw = setMode(handle = input, mode = saved and FLAGS_OFF_IN_RAW_MODE.inv())
        if (isRaw) savedMode.updateAndGet { current -> current ?: saved }
        return isRaw
    }

    override fun leaveRawMode() {
        savedMode.getAndSet(null)?.let { saved -> setMode(handle = input, mode = saved) }
    }

    override fun read(timeout: Duration): String? {
        val milliseconds = timeout.inWholeMilliseconds.coerceIn(minimumValue = 0, maximumValue = Int.MAX_VALUE.toLong())
        val waited = functions.callForNumber(waitForSingleObject, input, milliseconds.toInt())
        if (waited != WAIT_OBJECT_0) return END_OF_INPUT.takeIf { waited == WAIT_FAILED }
        val keys = readKeys(RECORD_COUNT)
        return inputOf(keys?.let { text -> withCompletedPair(text = text, records = PAIR_COMPLETION_RECORDS) })
    }

    override fun windowSize(): WindowSize? = Arena.ofConfined().use { arena ->
        val output = outputs.firstOrNull() ?: return null
        val info = arena.allocate(SCREEN_BUFFER_INFO_SIZE, SCREEN_BUFFER_INFO_ALIGNMENT)
        val isKnown = functions.callForNumber(getConsoleScreenBufferInfo, output, info) != FAILED
        val columns = info.get(JAVA_SHORT, WINDOW_RIGHT_OFFSET) - info.get(JAVA_SHORT, WINDOW_LEFT_OFFSET) + 1
        val rows = info.get(JAVA_SHORT, WINDOW_BOTTOM_OFFSET) - info.get(JAVA_SHORT, WINDOW_TOP_OFFSET) + 1
        WindowSize(columns = columns, rows = rows).takeIf { isKnown }
    }

    private fun enableVirtualTerminalOf(output: MemorySegment): Boolean {
        val mode = modeOf(output) ?: return false
        return setMode(handle = output, mode = mode or ENABLE_VIRTUAL_TERMINAL_PROCESSING)
    }

    private fun modeOf(handle: MemorySegment): Int? = Arena.ofConfined().use { arena ->
        val mode = arena.allocate(JAVA_INT)
        val isConsole = functions.callForNumber(getConsoleMode, handle, mode) != FAILED
        mode.get(JAVA_INT, 0).takeIf { isConsole }
    }

    private fun setMode(handle: MemorySegment, mode: Int): Boolean =
        functions.callForNumber(setConsoleMode, handle, mode) != FAILED

    private fun readKeys(limit: Int): String? = Arena.ofConfined().use { arena ->
        val records = arena.allocate(RECORD_SIZE * limit, RECORD_ALIGNMENT)
        val count = arena.allocate(JAVA_INT)
        val isRead = functions.callForNumber(readConsoleInput, input, records, limit, count) != FAILED
        val readCount = count.get(JAVA_INT, 0).coerceIn(minimumValue = 0, maximumValue = limit)
        val text = List(readCount) { index -> keyText(records.asSlice(index * RECORD_SIZE, RECORD_SIZE)) }
        text.joinToString(separator = "").takeIf { isRead }
    }

    private tailrec fun withCompletedPair(text: String, records: Int): String {
        val isSplit = text.lastOrNull()?.isHighSurrogate() == true
        if (!isSplit || records == 0 || !hasPendingInput()) return text
        val next = readKeys(limit = 1).orEmpty()
        return withCompletedPair(text = text + next, records = records - 1)
    }

    private fun hasPendingInput(): Boolean = Arena.ofConfined().use { arena ->
        val pending = arena.allocate(JAVA_INT)
        val isKnown = functions.callForNumber(getNumberOfConsoleInputEvents, input, pending) != FAILED
        isKnown && pending.get(JAVA_INT, 0) > 0
    }
}

internal fun standardWindowsConsole(functions: ForeignFunctions): WindowsConsole {
    val handleOf = { id: Int -> functions.call(getStdHandle, listOf(id)) as? MemorySegment ?: MemorySegment.NULL }
    return WindowsConsole(
        functions = functions,
        input = handleOf(STD_INPUT_HANDLE),
        outputs = listOf(handleOf(STD_OUTPUT_HANDLE), handleOf(STD_ERROR_HANDLE)),
    )
}

private fun inputOf(text: String?): String? {
    if (text == null) return END_OF_INPUT
    return text.takeIf { text.isNotEmpty() }
}

private fun keyText(record: MemorySegment): String {
    if (record.get(JAVA_SHORT, 0).toInt() != KEY_EVENT) return ""
    return consoleKeyText(
        isKeyDown = record.get(JAVA_INT, KEY_DOWN_OFFSET) != 0,
        repeatCount = record.get(JAVA_SHORT, REPEAT_COUNT_OFFSET).toInt() and SHORT_MASK,
        virtualKey = record.get(JAVA_SHORT, VIRTUAL_KEY_OFFSET).toInt() and SHORT_MASK,
        character = record.get(JAVA_CHAR, CHARACTER_OFFSET),
    )
}
