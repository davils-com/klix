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

import com.davils.klix.core.fixture.ExpectedTermios
import com.davils.klix.core.fixture.FakeFunctions
import com.davils.klix.core.fixture.PseudoTerminal
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.JAVA_SHORT
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val FILLED: Byte = -1
private const val ALL_SET: Long = -1
private const val TCSETATTR: String = "tcsetattr"
private const val POLL: String = "poll"
private const val READ: String = "read"
private const val IOCTL: String = "ioctl"
private const val STANDARD_INPUT: Int = 0
private const val STANDARD_OUTPUT: Int = 1
private const val TCSANOW: Int = 0
private const val TCSAFLUSH: Int = 2
private const val FAILED: Int = -1
private const val READY: Int = 1
private const val TIMED_OUT: Int = 0
private const val COLUMNS_OFFSET: Long = 2
private const val COLUMNS: Int = 100
private const val ROWS: Int = 40
private const val TYPED: String = "a\u001B[B"
private const val END_OF_INPUT: String = "\u0004"
private const val POLL_MILLISECONDS: Int = 50

private val POLL_TIMEOUT = POLL_MILLISECONDS.milliseconds
private val osName: String = System.getProperty("os.name").orEmpty()
private val isWindows: Boolean = osName.startsWith("Windows")
private val isMac: Boolean = osName.startsWith("Mac")

class PosixConsoleTest : FunSpec({
    listOf(ExpectedTermios.LINUX, ExpectedTermios.MACOS).forEach { case ->
        context("enterRawMode with the ${case.name} layout") {
            test("clears the raw flags at the offsets of the layout") {
                val functions = FakeFunctions(answers = modeAnswers())

                val isRaw = PosixConsole(functions = functions, layout = case.layout).enterRawMode()

                isRaw shouldBe true
                functions.callsOf(TCSETATTR).map { call -> call.arguments } shouldBe listOf(
                    listOf(STANDARD_INPUT, TCSAFLUSH, rawBytesOf(case)),
                )
            }

            test("keeps the first saved mode when entered twice") {
                val functions = FakeFunctions(answers = modeAnswers(laterFill = 0))
                val console = PosixConsole(functions = functions, layout = case.layout)

                console.enterRawMode()
                console.enterRawMode()
                console.leaveRawMode()

                functions.callsOf(TCSETATTR).last().arguments shouldBe
                    listOf(STANDARD_INPUT, TCSANOW, List(case.size) { FILLED })
            }

            test("keeps the mode when the terminal refuses raw mode") {
                val functions = FakeFunctions(answers = modeAnswers(setResult = FAILED))
                val console = PosixConsole(functions = functions, layout = case.layout)

                val isRaw = console.enterRawMode()
                console.leaveRawMode()

                isRaw shouldBe false
                functions.callsOf(TCSETATTR).size shouldBe 1
            }

            test("changes nothing for a descriptor that is no terminal") {
                val functions = FakeFunctions(answers = modeAnswers(getResult = FAILED))

                val isRaw = PosixConsole(functions = functions, layout = case.layout).enterRawMode()

                isRaw shouldBe false
                functions.callsOf(TCSETATTR) shouldBe emptyList()
            }
        }

        context("leaveRawMode with the ${case.name} layout") {
            test("restores the saved bytes once") {
                val functions = FakeFunctions(answers = modeAnswers())
                val console = PosixConsole(functions = functions, layout = case.layout)

                console.enterRawMode()
                console.leaveRawMode()
                console.leaveRawMode()

                functions.callsOf(TCSETATTR).map { call -> call.arguments } shouldBe listOf(
                    listOf(STANDARD_INPUT, TCSAFLUSH, rawBytesOf(case)),
                    listOf(STANDARD_INPUT, TCSANOW, List(case.size) { FILLED }),
                )
            }

            test("calls nothing when raw mode is off") {
                val functions = FakeFunctions(answers = modeAnswers())

                PosixConsole(functions = functions, layout = case.layout).leaveRawMode()

                functions.calls shouldBe emptyList()
            }
        }

        context("read with the ${case.name} layout") {
            test("passes nfds at the width of the layout") {
                val functions = FakeFunctions(answers = readAnswers(listOf(TYPED.encodeToByteArray())))

                val typed = PosixConsole(functions = functions, layout = case.layout).read(POLL_TIMEOUT)

                val poll = functions.callsOf(POLL).single()
                typed shouldBe TYPED
                poll.arguments[1] shouldBe case.nfds
                poll.arguments[1]::class shouldBe case.nfds::class
                poll.arguments[2] shouldBe POLL_MILLISECONDS
            }

            test("returns nothing when nothing arrives in time") {
                val functions = FakeFunctions(answers = mapOf(POLL to { _ -> TIMED_OUT }))

                val typed = PosixConsole(functions = functions, layout = case.layout).read(POLL_TIMEOUT)

                typed shouldBe null
                functions.callsOf(READ) shouldBe emptyList()
            }

            test("reads the end of input") {
                val functions = FakeFunctions(answers = readAnswers(listOf(ByteArray(0))))

                PosixConsole(functions = functions, layout = case.layout).read(POLL_TIMEOUT) shouldBe END_OF_INPUT
            }

            test("reads the end of input when reading fails") {
                val functions = FakeFunctions(answers = readAnswers(listOf(null)))

                PosixConsole(functions = functions, layout = case.layout).read(POLL_TIMEOUT) shouldBe END_OF_INPUT
            }

            test("keeps a character split across two reads whole") {
                val bytes = "é".encodeToByteArray()
                val lead = bytes.copyOfRange(fromIndex = 0, toIndex = 1)
                val continuation = bytes.copyOfRange(fromIndex = 1, toIndex = 2)
                val chunks = listOf(lead, continuation)
                val functions = FakeFunctions(answers = readAnswers(chunks))
                val console = PosixConsole(functions = functions, layout = case.layout)

                listOf(console.read(POLL_TIMEOUT), console.read(POLL_TIMEOUT)) shouldBe listOf(null, "é")
            }
        }

        context("windowSize with the ${case.name} layout") {
            test("calls ioctl variadically") {
                val functions = FakeFunctions(answers = mapOf(IOCTL to ::windowAnswer))

                val size = PosixConsole(functions = functions, layout = case.layout).windowSize()

                val ioctl = functions.callsOf(IOCTL).single()
                ioctl.function.firstVariadic shouldBe 2
                ioctl.arguments.take(2) shouldBe listOf(STANDARD_OUTPUT, case.windowRequest)
                listOf(size?.columns, size?.rows) shouldBe listOf(COLUMNS, ROWS)
            }

            test("knows no size when ioctl fails") {
                val functions = FakeFunctions(answers = mapOf(IOCTL to { _ -> FAILED }))

                PosixConsole(functions = functions, layout = case.layout).windowSize() shouldBe null
            }
        }
    }

    context("a real pseudo-terminal") {
        val layout = TermiosLayout.MACOS.takeIf { isMac } ?: TermiosLayout.LINUX

        test("switches echo and lines off, reads what is typed and restores the mode").config(enabled = !isWindows) {
            val functions = systemFunctions(null)
            PseudoTerminal(functions = functions, layout = layout).use { terminal ->
                val follower = terminal.follower
                val console = PosixConsole(functions = functions, layout = layout, input = follower, output = follower)

                console.enterRawMode() shouldBe true
                val raw = flagsOf(mode = terminal.mode(), layout = layout)
                terminal.type(TYPED)
                val typed = console.read(1.seconds)
                val idle = console.read(10.milliseconds)
                val echoed = terminal.echoed(10.milliseconds)
                console.leaveRawMode()
                val restored = flagsOf(mode = terminal.mode(), layout = layout)

                listOf(terminal.leader >= 0, follower >= 0) shouldBe listOf(true, true)
                raw shouldBe listOf(true, true, 1, 0)
                listOf(typed, idle, echoed) shouldBe listOf(TYPED, null, null)
                restored.first() shouldBe false
            }
        }

        test("reads the end of input when the leader hangs up").config(enabled = !isWindows) {
            val functions = systemFunctions(null)
            PseudoTerminal(functions = functions, layout = layout).use { terminal ->
                val follower = terminal.follower
                val console = PosixConsole(functions = functions, layout = layout, input = follower, output = follower)

                terminal.hangUp()

                console.read(1.seconds) shouldBe END_OF_INPUT
            }
        }

        test("reports the window size").config(enabled = !isWindows) {
            val functions = systemFunctions(null)
            PseudoTerminal(functions = functions, layout = layout).use { terminal ->
                val follower = terminal.follower
                val console = PosixConsole(functions = functions, layout = layout, input = follower, output = follower)

                terminal.resize(columns = COLUMNS, rows = ROWS)
                val size = console.windowSize()

                listOf(size?.columns, size?.rows) shouldBe listOf(COLUMNS, ROWS)
            }
        }
    }
})

private fun flagsOf(mode: ByteArray, layout: TermiosLayout): List<Any> {
    val case = listOf(ExpectedTermios.LINUX, ExpectedTermios.MACOS).single { case -> case.layout == layout }
    val bytes = ByteBuffer.wrap(mode).order(ByteOrder.nativeOrder())
    val local = flagsAt(bytes = bytes, width = case.flagSize, offset = case.localOffset)
    val input = flagsAt(bytes = bytes, width = case.flagSize, offset = case.inputOffset)
    return listOf(
        local and case.localFlags == 0L,
        input and case.inputFlags == 0L,
        bytes.get(case.controlOffset + case.vmin).toInt(),
        bytes.get(case.controlOffset + case.vtime).toInt(),
    )
}

private fun flagsAt(bytes: ByteBuffer, width: Int, offset: Int): Long {
    if (width == Int.SIZE_BYTES) return bytes.getInt(offset).toLong()
    return bytes.getLong(offset)
}

private fun rawBytesOf(case: ExpectedTermios): List<Byte> {
    val bytes = ByteBuffer.wrap(ByteArray(case.size) { FILLED }).order(ByteOrder.nativeOrder())
    putFlags(bytes = bytes, width = case.flagSize, offset = case.localOffset, value = ALL_SET and case.localFlags.inv())
    putFlags(bytes = bytes, width = case.flagSize, offset = case.inputOffset, value = ALL_SET and case.inputFlags.inv())
    bytes.put(case.controlOffset + case.vmin, 1)
    bytes.put(case.controlOffset + case.vtime, 0)
    return bytes.array().toList()
}

private fun putFlags(bytes: ByteBuffer, width: Int, offset: Int, value: Long) {
    if (width == Int.SIZE_BYTES) {
        bytes.putInt(offset, value.toInt())
        return
    }
    bytes.putLong(offset, value)
}

private fun modeAnswers(
    getResult: Int = 0,
    setResult: Int = 0,
    laterFill: Byte = FILLED,
): Map<String, (List<Any>) -> Any> {
    val fills = ArrayDeque(listOf(FILLED))
    return mapOf(
        "tcgetattr" to { arguments ->
            segmentOf(arguments = arguments, index = 1).fill(fills.removeFirstOrNull() ?: laterFill)
            getResult
        },
        TCSETATTR to { _ -> setResult },
    )
}

private fun readAnswers(chunks: List<ByteArray?>): Map<String, (List<Any>) -> Any> {
    val pending = ArrayDeque(chunks)
    return mapOf(
        POLL to { _ -> READY },
        READ to { arguments ->
            readInto(segment = segmentOf(arguments = arguments, index = 1), chunk = pending.removeFirst())
        },
    )
}

private fun readInto(segment: MemorySegment, chunk: ByteArray?): Long {
    val bytes = chunk ?: return FAILED.toLong()
    MemorySegment.copy(MemorySegment.ofArray(bytes), 0, segment, 0, bytes.size.toLong())
    return bytes.size.toLong()
}

private fun windowAnswer(arguments: List<Any>): Any {
    val size = segmentOf(arguments = arguments, index = 2)
    size.set(JAVA_SHORT, 0, ROWS.toShort())
    size.set(JAVA_SHORT, COLUMNS_OFFSET, COLUMNS.toShort())
    return 0
}

private fun segmentOf(arguments: List<Any>, index: Int): MemorySegment = arguments[index] as MemorySegment
