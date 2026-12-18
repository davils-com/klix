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

import com.davils.klix.core.fixture.FakeDevice
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.time.Duration.Companion.milliseconds

private val POLL = 1.milliseconds
private const val ENTER: String = "enterRawMode"
private const val LEAVE: String = "leaveRawMode"
private const val WIDE: Int = 100
private const val TALL: Int = 40
private const val DEFAULT_COLUMNS: Int = 80
private const val DEFAULT_ROWS: Int = 24

class StandardTerminalTest : FunSpec({
    context("rawInput") {
        test("hands out what was typed in raw mode") {
            val device = FakeDevice(chunks = listOf("a", null, "b"))

            val typed = rawInput(device, POLL) { input -> input.take(2).toList() }

            typed shouldBe listOf("a", "b")
            device.calls shouldBe listOf(ENTER, LEAVE)
        }

        test("ends the input with Ctrl+D at the end of input") {
            val device = FakeDevice(chunks = emptyList())

            val typed = rawInput(device, POLL) { input -> input.toList() }

            typed shouldBe listOf("\u0004")
        }

        test("leaves raw mode when the block throws") {
            val device = FakeDevice()

            shouldThrow<IllegalStateException> {
                rawInput(device, POLL) { error("boom") }
            }

            device.calls.last() shouldBe LEAVE
        }

        test("leaves raw mode when cancelled") {
            val device = FakeDevice(isInputEnding = false)

            coroutineScope {
                val job = launch { rawInput(device, POLL) { input -> input.collect() } }
                while (device.calls.isEmpty()) yield()
                job.cancelAndJoin()
            }

            device.calls.last() shouldBe LEAVE
        }

        test("refuses a device that cannot enter raw mode") {
            val device = FakeDevice(isRawModeSupported = false)

            shouldThrow<IllegalStateException> {
                rawInput(device, POLL) { input -> input.toList() }
            }

            device.calls shouldBe listOf(ENTER)
        }
    }

    context("input of a standard terminal") {
        test("reads input when its device does") {
            val terminals = listOf(true, false).map { hasInput -> StandardTerminal(FakeDevice(hasInput = hasInput)) }

            terminals.map { terminal -> terminal.hasInput } shouldBe listOf(true, false)
        }
    }

    context("the size of a standard terminal") {
        test("reports the size of the device") {
            val terminal = StandardTerminal(FakeDevice(size = WindowSize(columns = WIDE, rows = TALL)))

            terminal.columns shouldBe WIDE
            terminal.rows shouldBe TALL
        }

        test("reports 80 x 24 without a size") {
            val terminal = StandardTerminal(FakeDevice(size = null))

            terminal.columns shouldBe DEFAULT_COLUMNS
            terminal.rows shouldBe DEFAULT_ROWS
        }

        test("reports at least one column and one row") {
            val terminal = StandardTerminal(FakeDevice(size = WindowSize(columns = 0, rows = 0)))

            terminal.columns shouldBe 1
            terminal.rows shouldBe 1
        }
    }

    context("reading input on a standard terminal") {
        test("reads through raw mode and leaves it again") {
            val device = FakeDevice(chunks = listOf("x"))

            val typed = StandardTerminal(device).readingInput { input -> input.take(1).toList() }

            typed shouldBe listOf("x")
            device.calls shouldBe listOf(ENTER, LEAVE)
        }
    }
})
