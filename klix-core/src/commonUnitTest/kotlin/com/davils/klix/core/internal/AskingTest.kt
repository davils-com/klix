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

import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.fixture.RecordingTerminal
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val CLEAR: String = "\r\u001B[J"
private const val UP_THREE: String = "\u001B[3A"
private const val TWO_ROWS: Int = 2
private const val ENDING: String = "\n$SHOW_CURSOR"

private val proceed: ConfirmPrompt = ConfirmPrompt(question = "Proceed?", default = true)
private val colours: SelectPrompt =
    SelectPrompt(question = "Colour", choices = listOf("red", "green", "blue"), cursor = 0)

private fun typing(vararg input: String, rows: Int = 24, hasStyles: Boolean = false): RecordingTerminal =
    RecordingTerminal(
        isInteractive = true,
        hasStyles = hasStyles,
        hasCursorControl = true,
        hasInput = true,
        input = input.toList(),
        rows = rows,
    )

class AskingTest : FunSpec({
    context("asked") {
        test("draws, redraws and summarises") {
            val terminal = typing("y")

            asked(terminal, proceed) shouldBe true

            terminal.stdout shouldBe HIDE_CURSOR +
                "$CLEAR? Proceed? (Y/n)" +
                "$CLEAR✔ Proceed? · yes" +
                ENDING
        }

        test("moves up over a frame of several lines") {
            val terminal = typing("\u001B[B", "\r")

            asked(terminal, colours) shouldBe 1

            terminal.stdout shouldBe HIDE_CURSOR +
                "$CLEAR? Colour  ↑/↓ enter\n❯ red\n  green\n  blue" +
                "$UP_THREE$CLEAR? Colour  ↑/↓ enter\n  red\n❯ green\n  blue" +
                "$UP_THREE$CLEAR✔ Colour · green" +
                ENDING
        }

        test("decodes an escape sequence split across chunks") {
            val terminal = typing("\u001B", "[B", "\r")

            asked(terminal, colours) shouldBe 1
        }

        test("reads several keys from one chunk and stops at the answer") {
            val terminal = typing("\u001B[B\u001B[B\r\u001B[B", "\u0003")

            asked(terminal, colours) shouldBe 2
        }

        test("keeps the cursor of a text prompt visible") {
            val terminal = typing("ab", "\r")

            val prompt = TextPrompt(question = "Name", isHidden = false, default = null, check = { null })

            val answer = asked(terminal, prompt)

            answer shouldBe "ab"
            terminal.stdout shouldBe "$CLEAR? Name\n› " +
                "\u001B[1A$CLEAR? Name\n› ab" +
                "\u001B[1A$CLEAR✔ Name · ab" +
                ENDING
        }

        test("draws a frame again only when a key changed it") {
            val terminal = typing(UP_SEQUENCE, "a", DOWN_SEQUENCE, "\r")
            val prompt = TextPrompt(question = "Name", isHidden = false, default = null, check = { null })

            asked(terminal, prompt) shouldBe "a"

            terminal.stdout shouldBe "$CLEAR? Name\n› " +
                "\u001B[1A$CLEAR? Name\n› a" +
                "\u001B[1A$CLEAR✔ Name · a" +
                ENDING
        }

        test("paints the frames on a terminal with styles") {
            val terminal = typing("n", hasStyles = true)

            asked(terminal, proceed) shouldBe false

            terminal.stdout shouldBe HIDE_CURSOR +
                "$CLEAR\u001B[36m? \u001B[0m\u001B[1mProceed?\u001B[0m\u001B[2m (Y/n)\u001B[0m" +
                "$CLEAR\u001B[32m✔ \u001B[0m\u001B[1mProceed?\u001B[0m\u001B[2m · \u001B[0m\u001B[36mno\u001B[0m" +
                ENDING
        }

        test("cuts a frame to one row less than the terminal has") {
            val terminal = typing("\r", rows = TWO_ROWS)

            asked(terminal, TextPrompt(question = "Name", isHidden = false, default = "x", check = { null }))

            terminal.stdout shouldBe "$CLEAR? Name  (default: x)" +
                "$CLEAR✔ Name · x" +
                ENDING
        }

        test("answers a secret with its default without showing it") {
            val terminal = typing("\r")
            val prompt = TextPrompt(question = "Token", isHidden = true, default = "s3cr3t", check = { null })

            asked(terminal, prompt) shouldBe "s3cr3t"

            terminal.stdout shouldBe "$CLEAR? Token  (typing is hidden)\n› " +
                "\u001B[1A$CLEAR✔ Token · ****" +
                ENDING
        }

        test("cancels on Ctrl+C") {
            val terminal = typing("\u0003")

            val failure = shouldThrow<CommandFailure> { asked(terminal, proceed) }

            failure.reason shouldBe "cancelled"
            failure.exitCode shouldBe CommandExitCodes.CANCELLED
            terminal.stdout.endsWith("✖ Proceed?$ENDING") shouldBe true
        }

        test("cancels on Ctrl+D") {
            val terminal = typing("\u0004")

            val failure = shouldThrow<CommandFailure> { asked(terminal, proceed) }

            failure.exitCode shouldBe CommandExitCodes.CANCELLED
            terminal.stdout.endsWith("✖ Proceed?$ENDING") shouldBe true
        }

        test("cancels at the end of input") {
            val terminal = typing()

            val failure = shouldThrow<CommandFailure> { asked(terminal, proceed) }

            failure.reason shouldBe "cancelled"
            failure.exitCode shouldBe CommandExitCodes.CANCELLED
            terminal.stdout shouldBe HIDE_CURSOR +
                "$CLEAR? Proceed? (Y/n)" +
                "$CLEAR✖ Proceed?" +
                ENDING
        }

        test("shows the cursor again when a check throws") {
            val terminal = typing("a", "\r")
            val prompt = TextPrompt(question = "Name", isHidden = false, default = null, check = { error("broken") })

            shouldThrow<IllegalStateException> { asked(terminal, prompt) }

            terminal.stdout.endsWith(ENDING) shouldBe true
        }

        test("writes nothing to the standard error") {
            val terminal = typing("\u001B[B", "\r")

            asked(terminal, colours)

            terminal.stderr shouldBe ""
        }
    }
})
