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

import com.davils.klix.core.fixture.FakeConsole
import com.davils.klix.core.fixture.FakeFunctions
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.milliseconds

private const val ENABLE_VIRTUAL_TERMINAL: String = "enableVirtualTerminal"
private const val IOCTL: String = "ioctl"
private const val FAKE_COLUMNS: Int = 100
private const val LINUX_WINDOW_REQUEST: Long = 0x5413
private const val MACOS_WINDOW_REQUEST: Long = 0x40087468

private val NO_COLOR: Map<String, String> = mapOf("NO_COLOR" to "1")
private val DUMB: Map<String, String> = mapOf("TERM" to "dumb")

class TerminalsTest : FunSpec({
    context("hasCursorControl") {
        test("keeps cursor control under NO_COLOR") {
            deviceOf(isInteractive = true, environment = NO_COLOR) { FakeConsole() }.hasCursorControl shouldBe true
        }

        test("shows no cursor control on a dumb terminal and leaves the console alone") {
            val created = mutableListOf<Console>()

            val device = deviceOf(isInteractive = true, environment = DUMB) { FakeConsole().also(created::add) }

            device.hasCursorControl shouldBe false
            created shouldBe emptyList()
        }

        test("shows no cursor control without a terminal and leaves the console alone") {
            val created = mutableListOf<Console>()

            val device = deviceOf(isInteractive = false, environment = emptyMap()) { FakeConsole().also(created::add) }

            device.hasCursorControl shouldBe false
            created shouldBe emptyList()
        }

        test("shows no cursor control when the console interprets no control sequences") {
            val device = deviceOf(isInteractive = true, environment = emptyMap()) {
                FakeConsole(isVirtualTerminal = false)
            }

            device.hasCursorControl shouldBe false
        }

        test("asks the console once, when cursor control is first needed") {
            val console = FakeConsole()
            val created = mutableListOf<Console>()
            val device = deviceOf(isInteractive = true, environment = emptyMap()) { console.also(created::add) }
            val createdBefore = created.size

            listOf(device.hasCursorControl, device.hasCursorControl) shouldBe listOf(true, true)
            listOf(createdBefore, created.size) shouldBe listOf(0, 1)
            console.calls shouldBe listOf(ENABLE_VIRTUAL_TERMINAL)
        }
    }

    context("hasStyles") {
        test("shows styles on an interactive terminal") {
            deviceOf(isInteractive = true, environment = emptyMap()) { FakeConsole() }.hasStyles shouldBe true
        }

        test("shows no styles when NO_COLOR is set") {
            deviceOf(isInteractive = true, environment = NO_COLOR) { FakeConsole() }.hasStyles shouldBe false
        }

        test("shows no styles when the console interprets no control sequences") {
            val device = deviceOf(isInteractive = true, environment = emptyMap()) {
                FakeConsole(isVirtualTerminal = false)
            }

            device.hasStyles shouldBe false
        }
    }

    context("raw input") {
        test("creates no console to leave raw mode") {
            val created = mutableListOf<Console>()

            deviceOf(isInteractive = true, environment = emptyMap()) { FakeConsole().also(created::add) }.leaveRawMode()

            created shouldBe emptyList()
        }

        test("hands raw mode, reading and the size to the console") {
            val console = FakeConsole()
            val device = deviceOf(isInteractive = true, environment = emptyMap()) { console }

            val isRaw = device.enterRawMode()
            val typed = device.read(1.milliseconds)
            val columns = device.windowSize()?.columns
            device.leaveRawMode()

            listOf(isRaw, typed, columns) shouldBe listOf(true, "a", FAKE_COLUMNS)
            console.calls shouldBe listOf("enterRawMode", "read", "windowSize", "leaveRawMode")
        }
    }

    context("standardDevice") {
        test("knows no size when the standard output is no terminal, as in a test run") {
            standardDevice().windowSize() shouldBe null
        }
    }

    context("consoleOf") {
        test("chooses the Windows console on Windows") {
            val libraries = mutableListOf<String?>()

            val console = consoleOf(osName = "Windows 11") { library ->
                libraries.add(library)
                FakeFunctions()
            }

            (console is WindowsConsole) shouldBe true
            libraries shouldBe listOf("kernel32")
        }

        test("chooses the termios of macOS on a Mac") {
            windowRequestOf("Mac OS X") shouldBe MACOS_WINDOW_REQUEST
        }

        test("chooses the termios of Linux everywhere else") {
            listOf(windowRequestOf("Linux"), windowRequestOf(null)) shouldBe
                listOf(LINUX_WINDOW_REQUEST, LINUX_WINDOW_REQUEST)
        }

        test("needs no foreign function to tell that a terminal interprets control sequences") {
            val functions = FakeFunctions()

            consoleOf(osName = "Linux") { functions }.enableVirtualTerminal() shouldBe true
            functions.calls shouldBe emptyList()
        }
    }
})

private fun windowRequestOf(osName: String?): Any {
    val functions = FakeFunctions()
    consoleOf(osName = osName) { library -> functions.takeIf { library == null } ?: FakeFunctions() }.windowSize()
    return functions.callsOf(IOCTL).single().arguments[1]
}
