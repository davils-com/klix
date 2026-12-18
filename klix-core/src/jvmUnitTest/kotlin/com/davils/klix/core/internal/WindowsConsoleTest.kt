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

import com.davils.klix.core.fixture.FakeFunctions
import com.davils.klix.core.fixture.KeyRecord
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_CHAR
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_SHORT
import java.nio.charset.StandardCharsets
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val GET_CONSOLE_MODE: String = "GetConsoleMode"
private const val SET_CONSOLE_MODE: String = "SetConsoleMode"
private const val WAIT: String = "WaitForSingleObject"
private const val READ_INPUT: String = "ReadConsoleInputW"
private const val PENDING_EVENTS: String = "GetNumberOfConsoleInputEvents"
private const val SUCCEEDED: Int = 1
private const val FAILED: Int = 0
private const val WAIT_OBJECT_0: Int = 0
private const val WAIT_TIMEOUT: Int = 0x102
private const val WAIT_FAILED: Int = -1
private const val ORIGINAL_INPUT_MODE: Int = 0x3F7
private const val FLAGS_OFF_IN_RAW_MODE: Int = 0x207
private const val ORIGINAL_OUTPUT_MODE: Int = 0x3
private const val VIRTUAL_TERMINAL_PROCESSING: Int = 0x4
private const val RECORD_SIZE: Long = 20
private const val RECORD_COUNT: Int = 32
private const val PAIR_COMPLETION_RECORDS: Int = 4
private const val KEY_DOWN_OFFSET: Long = 4
private const val REPEAT_OFFSET: Long = 8
private const val VIRTUAL_KEY_OFFSET: Long = 10
private const val CHARACTER_OFFSET: Long = 14
private const val KEY_DOWN: Int = 1
private const val KEY_UP: Int = 0
private const val MOUSE_EVENT: Short = 2
private const val VK_A: Int = 0x41
private const val VK_C: Int = 0x43
private const val VK_DOWN: Int = 0x28
private const val VK_PACKET: Int = 0xE7
private const val NO_CHARACTER: Char = '\u0000'
private const val HIGH_SURROGATE: Char = '\uD83D'
private const val LOW_SURROGATE: Char = '\uDE00'
private const val END_OF_INPUT: String = "\u0004"
private const val TYPED: String = "a\u001B[B\u0003"
private const val WINDOW_RIGHT: Short = 99
private const val WINDOW_BOTTOM: Short = 39
private const val WINDOW_LEFT_OFFSET: Long = 10
private const val WINDOW_TOP_OFFSET: Long = 12
private const val WINDOW_RIGHT_OFFSET: Long = 14
private const val WINDOW_BOTTOM_OFFSET: Long = 16
private const val INPUT_ADDRESS: Long = 10
private const val OUTPUT_ADDRESS: Long = 11
private const val ERROR_ADDRESS: Long = 12
private const val STD_INPUT_HANDLE: Int = -10
private const val STD_OUTPUT_HANDLE: Int = -11
private const val STD_ERROR_HANDLE: Int = -12
private const val GENERIC_READ_WRITE: Int = 0xC0000000.toInt()
private const val FILE_SHARE_READ_WRITE: Int = 0x3
private const val OPEN_EXISTING: Int = 3
private const val INVALID_HANDLE: Long = -1

private val POLL = 50.milliseconds
private val osName: String = System.getProperty("os.name").orEmpty()
private val isWindows: Boolean = osName.startsWith("Windows")
private val input: MemorySegment = MemorySegment.ofAddress(INPUT_ADDRESS)
private val outputs: List<MemorySegment> =
    listOf(MemorySegment.ofAddress(OUTPUT_ADDRESS), MemorySegment.ofAddress(ERROR_ADDRESS))

private val highSurrogate: KeyRecord = KeyRecord(state = KEY_DOWN, virtualKey = VK_PACKET, character = HIGH_SURROGATE)
private val lowSurrogate: KeyRecord = KeyRecord(state = KEY_DOWN, virtualKey = VK_PACKET, character = LOW_SURROGATE)

private val typedRecords: List<KeyRecord> = listOf(
    KeyRecord(state = KEY_DOWN, virtualKey = VK_A, character = 'a'),
    KeyRecord(state = KEY_UP, virtualKey = VK_A, character = 'a'),
    KeyRecord(state = KEY_DOWN, virtualKey = VK_DOWN, character = NO_CHARACTER),
    KeyRecord(state = KEY_DOWN, virtualKey = VK_C, character = '\u0003'),
)

class WindowsConsoleTest : FunSpec({
    context("enterRawMode") {
        test("clears line input, echo, Ctrl+C processing and virtual terminal input") {
            val functions = FakeFunctions(answers = modeAnswers(mode = ORIGINAL_INPUT_MODE))

            val isRaw = consoleOf(functions).enterRawMode()

            isRaw shouldBe true
            functions.callsOf(SET_CONSOLE_MODE).map { call -> call.arguments } shouldBe listOf(
                listOf(INPUT_ADDRESS, ORIGINAL_INPUT_MODE and FLAGS_OFF_IN_RAW_MODE.inv()),
            )
        }

        test("changes nothing for a handle that is no console") {
            val functions = FakeFunctions(answers = modeAnswers(mode = ORIGINAL_INPUT_MODE, getResult = FAILED))

            consoleOf(functions).enterRawMode() shouldBe false
            functions.callsOf(SET_CONSOLE_MODE) shouldBe emptyList()
        }

        test("keeps the first saved mode when entered twice") {
            val rawMode = ORIGINAL_INPUT_MODE and FLAGS_OFF_IN_RAW_MODE.inv()
            val answers = modeAnswers(mode = ORIGINAL_INPUT_MODE, laterMode = rawMode)
            val functions = FakeFunctions(answers = answers)
            val console = consoleOf(functions)

            console.enterRawMode()
            console.enterRawMode()
            console.leaveRawMode()

            functions.callsOf(SET_CONSOLE_MODE).last().arguments shouldBe listOf(INPUT_ADDRESS, ORIGINAL_INPUT_MODE)
        }

        test("saves nothing when the console refuses raw mode") {
            val functions = FakeFunctions(answers = modeAnswers(mode = ORIGINAL_INPUT_MODE, setResult = FAILED))
            val console = consoleOf(functions)

            val isRaw = console.enterRawMode()
            console.leaveRawMode()

            isRaw shouldBe false
            functions.callsOf(SET_CONSOLE_MODE).size shouldBe 1
        }
    }

    context("leaveRawMode") {
        test("restores the saved mode once") {
            val functions = FakeFunctions(answers = modeAnswers(mode = ORIGINAL_INPUT_MODE))
            val console = consoleOf(functions)

            console.enterRawMode()
            console.leaveRawMode()
            console.leaveRawMode()

            functions.callsOf(SET_CONSOLE_MODE).last().arguments shouldBe listOf(INPUT_ADDRESS, ORIGINAL_INPUT_MODE)
            functions.callsOf(SET_CONSOLE_MODE).size shouldBe 2
        }
    }

    context("read") {
        test("reads key records") {
            val functions = FakeFunctions(answers = readAnswers(batches = listOf(typedRecords)))

            val typed = consoleOf(functions).read(POLL)

            typed shouldBe TYPED
            functions.callsOf(WAIT).single().arguments shouldBe listOf(INPUT_ADDRESS, POLL.inWholeMilliseconds.toInt())
        }

        test("keeps a surrogate pair whole when its halves arrive in two reads") {
            val batches = listOf(listOf(highSurrogate), listOf(lowSurrogate))
            val functions = FakeFunctions(answers = readAnswers(batches = batches))

            val typed = consoleOf(functions).read(POLL)

            typed shouldBe "$HIGH_SURROGATE$LOW_SURROGATE"
            functions.callsOf(READ_INPUT).map { call -> call.arguments[2] } shouldBe listOf(RECORD_COUNT, 1)
        }

        test("returns the half of a pair when nothing more is pending") {
            val functions = FakeFunctions(answers = readAnswers(batches = listOf(listOf(highSurrogate))))

            consoleOf(functions).read(POLL) shouldBe HIGH_SURROGATE.toString()
        }

        test("returns the half of a pair when the pending events are unknown") {
            val batches = listOf(listOf(highSurrogate), listOf(lowSurrogate))
            val functions = FakeFunctions(answers = readAnswers(batches = batches, pendingResult = FAILED))

            consoleOf(functions).read(POLL) shouldBe HIGH_SURROGATE.toString()
        }

        test("returns the half of a pair when its other half cannot be read") {
            val functions = FakeFunctions(answers = readAnswers(batches = listOf(listOf(highSurrogate), null)))

            consoleOf(functions).read(POLL) shouldBe HIGH_SURROGATE.toString()
        }

        test("reads at most four more records to complete a pair") {
            val batches = List(PAIR_COMPLETION_RECORDS + 2) { listOf(highSurrogate) }
            val functions = FakeFunctions(answers = readAnswers(batches = batches))

            val typed = consoleOf(functions).read(POLL)

            typed shouldBe HIGH_SURROGATE.toString().repeat(PAIR_COMPLETION_RECORDS + 1)
            functions.callsOf(READ_INPUT).size shouldBe PAIR_COMPLETION_RECORDS + 1
        }

        test("waits in slices") {
            val functions = FakeFunctions(answers = mapOf(WAIT to { _ -> WAIT_TIMEOUT }))

            consoleOf(functions).read(POLL) shouldBe null
            functions.callsOf(READ_INPUT) shouldBe emptyList()
        }

        test("ends the input when the handle cannot be waited on") {
            val functions = FakeFunctions(answers = mapOf(WAIT to { _ -> WAIT_FAILED }))

            consoleOf(functions).read(POLL) shouldBe END_OF_INPUT
        }

        test("ends the input when the records cannot be read") {
            val functions = FakeFunctions(answers = mapOf(WAIT to { _ -> WAIT_OBJECT_0 }))

            consoleOf(functions).read(POLL) shouldBe END_OF_INPUT
        }

        test("returns nothing for records that are no keys") {
            val mouse = KeyRecord(state = KEY_DOWN, virtualKey = VK_A, character = 'a', type = MOUSE_EVENT)
            val functions = FakeFunctions(answers = readAnswers(batches = listOf(listOf(mouse))))

            consoleOf(functions).read(POLL) shouldBe null
        }
    }

    context("enableVirtualTerminal") {
        test("switches on virtual terminal processing for every output") {
            val functions = FakeFunctions(answers = modeAnswers(mode = ORIGINAL_OUTPUT_MODE))

            val isEnabled = consoleOf(functions).enableVirtualTerminal()

            isEnabled shouldBe true
            functions.callsOf(SET_CONSOLE_MODE).map { call -> call.arguments } shouldBe listOf(
                listOf(OUTPUT_ADDRESS, ORIGINAL_OUTPUT_MODE or VIRTUAL_TERMINAL_PROCESSING),
                listOf(ERROR_ADDRESS, ORIGINAL_OUTPUT_MODE or VIRTUAL_TERMINAL_PROCESSING),
            )
        }

        test("refuses when an output is no console") {
            val functions = FakeFunctions(answers = modeAnswers(mode = ORIGINAL_OUTPUT_MODE, getResult = FAILED))

            consoleOf(functions).enableVirtualTerminal() shouldBe false
            functions.callsOf(SET_CONSOLE_MODE) shouldBe emptyList()
        }
    }

    context("windowSize") {
        test("reports the window") {
            val functions = FakeFunctions(answers = mapOf("GetConsoleScreenBufferInfo" to ::windowAnswer))

            val size = consoleOf(functions).windowSize()

            val call = functions.calls.single()
            listOf(size?.columns, size?.rows) shouldBe listOf(WINDOW_RIGHT + 1, WINDOW_BOTTOM + 1)
            call.arguments.first() shouldBe OUTPUT_ADDRESS
        }

        test("knows no size of a handle that is no console") {
            consoleOf(FakeFunctions()).windowSize() shouldBe null
        }

        test("knows no size without an output") {
            WindowsConsole(functions = FakeFunctions(), input = input, outputs = emptyList()).windowSize() shouldBe null
        }
    }

    context("standardWindowsConsole") {
        test("takes the standard handles of the process") {
            val handles = mapOf(
                STD_INPUT_HANDLE to INPUT_ADDRESS,
                STD_OUTPUT_HANDLE to OUTPUT_ADDRESS,
                STD_ERROR_HANDLE to ERROR_ADDRESS,
            )
            val standardHandles: Map<String, (List<Any>) -> Any> = mapOf(
                "GetStdHandle" to { arguments -> MemorySegment.ofAddress(handles.getValue(arguments[0] as Int)) },
            )
            val functions = FakeFunctions(answers = modeAnswers(mode = ORIGINAL_OUTPUT_MODE) + standardHandles)
            val console = standardWindowsConsole(functions)

            console.enterRawMode()
            console.enableVirtualTerminal()

            functions.callsOf(GET_CONSOLE_MODE).map { call -> call.arguments[0] } shouldBe
                listOf(INPUT_ADDRESS, OUTPUT_ADDRESS, ERROR_ADDRESS)
        }
    }

    context("a real console") {
        test("switches the mode, reads injected keys and restores the mode").config(enabled = isWindows) {
            val functions = systemFunctions("kernel32")
            withConsole(functions) { input, output ->
                val console = WindowsConsole(functions = functions, input = input, outputs = listOf(output))
                val host = consoleModeOf(functions = functions, handle = input)

                functions.callForNumber(flushInput, input)
                val isRaw = console.enterRawMode()
                val raw = consoleModeOf(functions = functions, handle = input)
                writeKeys(functions = functions, handle = input, records = typedRecords)
                val typed = console.read(1.seconds)
                val idle = console.read(10.milliseconds)
                console.leaveRawMode()
                val restored = consoleModeOf(functions = functions, handle = input)
                val columns = console.windowSize()?.columns ?: 0
                val rows = console.windowSize()?.rows ?: 0

                isRaw shouldBe true
                raw and FLAGS_OFF_IN_RAW_MODE shouldBe 0
                listOf(typed, idle) shouldBe listOf(TYPED, null)
                restored shouldBe host
                console.enableVirtualTerminal() shouldBe true
                listOf(columns >= 1, rows >= 1) shouldBe listOf(true, true)
            }
        }
    }
})

private val allocConsole: ForeignFunction =
    ForeignFunction(name = "AllocConsole", descriptor = FunctionDescriptor.of(JAVA_INT))
private val freeConsole: ForeignFunction =
    ForeignFunction(name = "FreeConsole", descriptor = FunctionDescriptor.of(JAVA_INT))
private val createFile: ForeignFunction = ForeignFunction(
    name = "CreateFileW",
    descriptor = FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS),
)
private val closeHandle: ForeignFunction =
    ForeignFunction(name = "CloseHandle", descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS))
private val getConsoleMode: ForeignFunction =
    ForeignFunction(name = GET_CONSOLE_MODE, descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS))
private val flushInput: ForeignFunction =
    ForeignFunction(name = "FlushConsoleInputBuffer", descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS))
private val writeInput: ForeignFunction = ForeignFunction(
    name = "WriteConsoleInputW",
    descriptor = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, ADDRESS),
)

private fun consoleOf(functions: FakeFunctions): WindowsConsole =
    WindowsConsole(functions = functions, input = input, outputs = outputs)

private fun modeAnswers(
    mode: Int,
    getResult: Int = SUCCEEDED,
    setResult: Int = SUCCEEDED,
    laterMode: Int = mode,
): Map<String, (List<Any>) -> Any> {
    val modes = ArrayDeque(listOf(mode))
    return mapOf(
        GET_CONSOLE_MODE to { arguments ->
            segmentOf(arguments = arguments, index = 1).set(JAVA_INT, 0, modes.removeFirstOrNull() ?: laterMode)
            getResult
        },
        SET_CONSOLE_MODE to { _ -> setResult },
    )
}

private fun readAnswers(
    batches: List<List<KeyRecord>?>,
    pendingResult: Int = SUCCEEDED,
): Map<String, (List<Any>) -> Any> {
    val pending = ArrayDeque(batches)
    return mapOf(
        WAIT to { _ -> WAIT_OBJECT_0 },
        PENDING_EVENTS to { arguments ->
            segmentOf(arguments = arguments, index = 1).set(JAVA_INT, 0, pending.size)
            pendingResult
        },
        READ_INPUT to { arguments -> readInto(arguments = arguments, records = pending.removeFirst()) },
    )
}

private fun readInto(arguments: List<Any>, records: List<KeyRecord>?): Int {
    val read = records ?: return FAILED
    fillRecords(segment = segmentOf(arguments = arguments, index = 1), records = read)
    segmentOf(arguments = arguments, index = 3).set(JAVA_INT, 0, read.size)
    return SUCCEEDED
}

private fun fillRecords(segment: MemorySegment, records: List<KeyRecord>) {
    records.forEachIndexed { index, record ->
        val slice = segment.asSlice(index * RECORD_SIZE, RECORD_SIZE)
        slice.set(JAVA_SHORT, 0, record.type)
        slice.set(JAVA_INT, KEY_DOWN_OFFSET, record.state)
        slice.set(JAVA_SHORT, REPEAT_OFFSET, 1)
        slice.set(JAVA_SHORT, VIRTUAL_KEY_OFFSET, record.virtualKey.toShort())
        slice.set(JAVA_CHAR, CHARACTER_OFFSET, record.character)
    }
}

private fun windowAnswer(arguments: List<Any>): Any {
    val info = segmentOf(arguments = arguments, index = 1)
    info.set(JAVA_SHORT, WINDOW_LEFT_OFFSET, 0)
    info.set(JAVA_SHORT, WINDOW_TOP_OFFSET, 0)
    info.set(JAVA_SHORT, WINDOW_RIGHT_OFFSET, WINDOW_RIGHT)
    info.set(JAVA_SHORT, WINDOW_BOTTOM_OFFSET, WINDOW_BOTTOM)
    return SUCCEEDED
}

private fun segmentOf(arguments: List<Any>, index: Int): MemorySegment = arguments[index] as MemorySegment

private fun <T> withConsole(functions: ForeignFunctions, block: (input: MemorySegment, output: MemorySegment) -> T): T {
    val isOwnConsole = functions.callForNumber(allocConsole) != 0L
    val input = openConsole(functions = functions, name = "CONIN$")
    val output = openConsole(functions = functions, name = "CONOUT$")
    try {
        listOf(input.address(), output.address()).contains(INVALID_HANDLE) shouldBe false
        return block(input, output)
    } finally {
        functions.callForNumber(closeHandle, output)
        functions.callForNumber(closeHandle, input)
        if (isOwnConsole) functions.callForNumber(freeConsole)
    }
}

private fun openConsole(functions: ForeignFunctions, name: String): MemorySegment = Arena.ofConfined().use { arena ->
    val fileName = arena.allocateFrom(name, StandardCharsets.UTF_16LE)
    val arguments = listOf(
        fileName,
        GENERIC_READ_WRITE,
        FILE_SHARE_READ_WRITE,
        MemorySegment.NULL,
        OPEN_EXISTING,
        0,
        MemorySegment.NULL,
    )
    functions.call(createFile, arguments) as? MemorySegment ?: MemorySegment.NULL
}

private fun consoleModeOf(functions: ForeignFunctions, handle: MemorySegment): Int = Arena.ofConfined().use { arena ->
    val mode = arena.allocate(JAVA_INT)
    functions.callForNumber(getConsoleMode, handle, mode) shouldBe 1L
    mode.get(JAVA_INT, 0)
}

private fun writeKeys(functions: ForeignFunctions, handle: MemorySegment, records: List<KeyRecord>) {
    Arena.ofConfined().use { arena ->
        val segment = arena.allocate(RECORD_SIZE * records.size, Int.SIZE_BYTES.toLong())
        fillRecords(segment = segment, records = records)
        val written = arena.allocate(JAVA_INT)
        functions.callForNumber(writeInput, handle, segment, records.size, written) shouldBe 1L
        written.get(JAVA_INT, 0) shouldBe records.size
    }
}
