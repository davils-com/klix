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
package com.davils.klix.core

import com.davils.klix.core.fixture.RecordingTerminal
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val OK: String = "ok"
private const val CREATED: String = "Created demo"
private const val SLOW: String = "slow disk"
private const val DISK_FULL: String = "disk full"

private suspend fun ran(hasStyles: Boolean, action: suspend RunScope.() -> Unit): RecordingTerminal {
    val terminal = RecordingTerminal(hasStyles = hasStyles)
    cli("tool") { run { action() } }.execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)
    return terminal
}

class StyleTest : FunSpec({
    context("styled") {
        test("paints the text on a terminal with styles") {
            val results = mutableListOf<String>()

            ran(hasStyles = true) { results += styled(OK, Style.GREEN) }

            results shouldBe listOf("\u001B[32mok\u001B[0m")
        }

        test("leaves the text plain on a terminal without styles") {
            val results = mutableListOf<String>()

            ran(hasStyles = false) { results += styled(OK, Style.GREEN) }

            results shouldBe listOf(OK)
        }

        test("escapes the escape sequences of the text") {
            val results = mutableListOf<String>()

            ran(hasStyles = false) { results += styled("a\u001B[2Jb") }

            results.single().contains('\u001B') shouldBe false
        }
    }

    context("success") {
        test("writes a green check mark and the message on a terminal with styles") {
            ran(hasStyles = true) { success(CREATED) }.stdout shouldBe "\u001B[32m✔\u001B[0m Created demo\n"
        }

        test("writes the message alone on a terminal without styles") {
            ran(hasStyles = false) { success(CREATED) }.stdout shouldBe "Created demo\n"
        }
    }

    context("warning") {
        test("writes a yellow label and the message on a terminal with styles") {
            ran(hasStyles = true) { warning(SLOW) }.stderr shouldBe "\u001B[33mwarning:\u001B[0m slow disk\n"
        }

        test("writes a plain label and the message on a terminal without styles") {
            ran(hasStyles = false) { warning(SLOW) }.stderr shouldBe "warning: slow disk\n"
        }
    }

    context("errors") {
        test("paint the label of fail red on a terminal with styles") {
            ran(hasStyles = true) { fail(DISK_FULL) }.stderr shouldBe "\u001B[31merror:\u001B[0m disk full\n"
        }
    }
})
