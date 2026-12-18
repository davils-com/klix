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
import com.davils.klix.core.fixture.hostileTexts
import com.davils.klix.core.fixture.prompting
import com.davils.klix.core.fixture.redraws
import com.davils.klix.core.fixture.withoutOwnSequences
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.alphanumeric
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private const val NARROW_COLUMNS: Int = 20
private const val SHORT_ROWS: Int = 4
private const val MAX_FRAME_LINES: Int = SHORT_ROWS - 1
private const val MAX_LINE_WIDTH: Int = NARROW_COLUMNS - 1
private const val MAX_CHOICES: Int = 12
private const val SECRET_LENGTH: Int = 4
private const val MAX_SECRET_LENGTH: Int = 64
private const val LINE_BREAK: String = "\n"
private const val SECRET_DEFAULT: String = "s3cr3t-default"

private val hostileChoices: Arb<List<String>> = Arb.list(hostileTexts, 1..MAX_CHOICES)

private fun typing(vararg input: String, columns: Int = 80, rows: Int = 24): RecordingTerminal = RecordingTerminal(
    isInteractive = true,
    hasStyles = true,
    hasCursorControl = true,
    hasInput = true,
    input = input.toList(),
    columns = columns,
    rows = rows,
)

private suspend fun <T> stdoutOf(terminal: RecordingTerminal, prompt: Prompt<T>): String {
    try {
        asked(terminal, prompt)
    } catch (failure: CommandFailure) {
        failure.exitCode shouldBe CommandExitCodes.CANCELLED
    }
    return terminal.stdout
}

private suspend fun shownLines(prompt: Prompt<*>, vararg input: String): List<String> {
    val stdout = stdoutOf(typing(*input), prompt)
    return withoutOwnSequences(stdout).split(LINE_BREAK)
}

private suspend fun narrowFrames(prompt: Prompt<*>, vararg input: String): List<List<String>> {
    val stdout = stdoutOf(typing(*input, columns = NARROW_COLUMNS, rows = SHORT_ROWS), prompt)
    val frames = stdout.split(redraws).drop(1)
    return frames.map { frame -> withoutOwnSequences(frame).split(LINE_BREAK) }
}

private fun codePointsOf(line: String): Int = line.count { character -> !character.isLowSurrogate() }

private fun fitsNarrowTerminal(frames: List<List<String>>): Boolean =
    frames.all { lines -> lines.size <= MAX_FRAME_LINES && lines.all { line -> codePointsOf(line) <= MAX_LINE_WIDTH } }

class PromptPropertyTest : FunSpec({
    test("a text prompt never shows a hostile question, default or input raw") {
        checkAll(hostileTexts, hostileTexts, hostileTexts) { question, default, typed ->
            val prompt = TextPrompt(question = question, isHidden = false, default = default, check = { it })

            val lines = shownLines(prompt, typed, "\r", "\u0003")

            lines.all { line -> isSafeToShow(line) } shouldBe true
        }
    }

    test("a confirm prompt never shows a hostile question raw") {
        checkAll(hostileTexts, hostileTexts) { question, typed ->
            val lines = shownLines(ConfirmPrompt(question = question, default = true), typed, "\r")

            lines.all { line -> isSafeToShow(line) } shouldBe true
        }
    }

    test("a select prompt never shows a hostile question or choice raw") {
        checkAll(hostileTexts, hostileChoices) { question, choices ->
            val prompt = SelectPrompt(question = question, choices = choices, cursor = 0)

            val lines = shownLines(prompt, DOWN_SEQUENCE, "\r")

            lines.all { line -> isSafeToShow(line) } shouldBe true
        }
    }

    test("a multi-select prompt never shows a hostile question or choice raw") {
        checkAll(hostileTexts, hostileChoices) { question, choices ->
            val prompt = MultiSelectPrompt(question = question, choices = choices, chosen = emptySet())

            val lines = shownLines(prompt, " ", DOWN_SEQUENCE, " ", "\r")

            lines.all { line -> isSafeToShow(line) } shouldBe true
        }
    }

    test("a secret prompt shows the same whatever is typed") {
        checkAll(Arb.string(minSize = SECRET_LENGTH)) { typed ->
            val prompt = TextPrompt(question = "Token", isHidden = true, default = SECRET_DEFAULT, check = { null })
            val reference = stdoutOf(typing("x".repeat(typed.length), "\r"), prompt)

            val stdout = stdoutOf(typing(typed, "\r"), prompt)

            val shown = withoutOwnSequences(stdout)
            stdout shouldBe reference
            shown.contains(typed) shouldBe false
            shown.contains(SECRET_DEFAULT) shouldBe false
        }
    }

    test("a secret typed key by key writes what typing nothing writes") {
        val prompt = TextPrompt(question = "Token", isHidden = true, default = null, check = { null })
        val reference = stdoutOf(prompting(listOf("\r")), prompt)

        checkAll(Arb.string(minSize = 1, maxSize = MAX_SECRET_LENGTH, codepoints = Codepoint.alphanumeric())) { typed ->
            val keys = typed.map { character -> character.toString() }

            val stdout = stdoutOf(prompting(keys + "\r"), prompt)

            stdout shouldBe reference
        }
    }

    test("no frame is wider or taller than a narrow and short terminal allows") {
        checkAll(hostileTexts, hostileChoices, hostileTexts) { question, choices, typed ->
            val padding = "x".repeat(NARROW_COLUMNS)
            val long = "$question$padding"
            val longChoices = listOf("$padding${choices.first()}") + choices
            val named = TextPrompt(question = long, isHidden = false, default = long, check = { null })
            val refusedSecret = TextPrompt(question = long, isHidden = true, default = null, check = { _ -> long })
            val frames = listOf(
                narrowFrames(named, padding, typed, "\r"),
                narrowFrames(refusedSecret, padding, typed, "\r"),
                narrowFrames(ConfirmPrompt(question = long, default = false), "\r"),
                narrowFrames(SelectPrompt(question = long, choices = longChoices, cursor = 0), DOWN_SEQUENCE, "\r"),
                narrowFrames(MultiSelectPrompt(question = long, choices = longChoices, chosen = emptySet()), " ", "\r"),
            )

            frames.all { prompt -> fitsNarrowTerminal(prompt) } shouldBe true
        }
    }
})
