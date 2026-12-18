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
@file:OptIn(DavilsInternal::class)

package com.davils.klix.core.internal

import com.davils.klix.core.Limits
import com.davils.klix.core.fixture.WIDE
import com.davils.klix.core.fixture.after
import com.davils.klix.core.fixture.shown
import com.davils.klix.core.fixture.shownAfter
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val QUESTION: String = "Name"
private const val ROWS: Int = 24
private const val SHORTEST: Int = 3
private const val ASKED: String = "? Name"
private const val TOO_SHORT: String = "too short"
private const val TYPED_SECRET: String = "hunter2"
private const val SECRET_QUESTION: String = "Token"
private const val SECRET_DEFAULT: String = "s3cr3t-default"
private const val NARROW: Int = 20
private const val ALPHABET: String = "abcdefghijklmnopqrstuvwxyz"
private const val FITTING_INPUT: String = "abcdefghijklmnopq"
private const val LONG_RUN: Int = 30
private const val HIGH_SURROGATE: Int = 0xD83D
private const val LOW_SURROGATE: Int = 0xDE00

private val HIGH_HALF: String = Char(HIGH_SURROGATE).toString()
private val LOW_HALF: String = Char(LOW_SURROGATE).toString()

private fun named(default: String? = null, check: (String) -> String? = { null }): TextPrompt =
    TextPrompt(question = QUESTION, isHidden = false, default = default, check = check)

private fun secret(): TextPrompt =
    TextPrompt(question = SECRET_QUESTION, isHidden = true, default = null, check = { null })

private fun checkedForLength(): TextPrompt = named { answer -> TOO_SHORT.takeIf { answer.length < SHORTEST } }

class TextPromptTest : FunSpec({
    context("frame") {
        test("asks the question and shows what is typed") {
            named().shownAfter(Key.text("ab")) shouldBe listOf(ASKED, "› ab")
        }

        test("shows the default while nothing is typed") {
            shown(named(default = "app").frame(rows = ROWS, columns = WIDE)) shouldBe
                listOf("? Name  (default: app)", "› ")
        }

        test("hides the default once something is typed") {
            named(default = "app").shownAfter(Key.text("x")) shouldBe listOf(ASKED, "› x")
        }

        test("shows the problem of the answer") {
            val prompt = checkedForLength()

            val frame = prompt.shownAfter(Key.text("ab"), Key.ENTER)

            val firstLine = frame.first()
            frame shouldBe listOf("? Name  too short", "› ab")
            firstLine.endsWith("  $TOO_SHORT") shouldBe true
        }

        test("clears the problem once the user types again") {
            val prompt = checkedForLength()

            val frame = prompt.shownAfter(Key.text("ab"), Key.ENTER, Key.text("c"))

            frame shouldBe listOf(ASKED, "› abc")
        }

        test("clears the problem on a backspace") {
            val prompt = checkedForLength()

            val frame = prompt.shownAfter(Key.text("ab"), Key.ENTER, Key.BACKSPACE)

            frame shouldBe listOf(ASKED, "› a")
        }

        test("hides what is typed into a secret") {
            val frame = secret().shownAfter(Key.text(TYPED_SECRET))

            frame shouldBe listOf("? Token  (typing is hidden)", "› ")
            frame[1].endsWith("› ") shouldBe true
        }

        test("shows the problem of a secret without what was typed") {
            val prompt = TextPrompt(question = SECRET_QUESTION, isHidden = true, default = null, check = { "is wrong" })

            val frame = prompt.shownAfter(Key.text(TYPED_SECRET), Key.ENTER)

            frame shouldBe listOf("? Token  is wrong", "› ")
        }

        test("shows the whole input while it fits one column short of the width") {
            named().shownAfter(Key.text(FITTING_INPUT), columns = NARROW) shouldBe listOf(ASKED, "› $FITTING_INPUT")
        }

        test("shows the end of an input that does not fit after an ellipsis") {
            named().shownAfter(Key.text(ALPHABET), columns = NARROW) shouldBe listOf(ASKED, "› …klmnopqrstuvwxyz")
        }

        test("moves the visible end of a long input on a backspace") {
            val frame = named().shownAfter(Key.text(ALPHABET), Key.BACKSPACE, columns = NARROW)

            frame shouldBe listOf(ASKED, "› …jklmnopqrstuvwxy")
        }

        test("chooses the end of a long input by its escaped width") {
            val typed = "a".repeat(LONG_RUN) + HIGH_HALF

            val frame = named().shownAfter(Key.text(typed), columns = NARROW)

            frame shouldBe listOf(ASKED, "› …aaaaaaaa\\u{D83D}")
        }

        test("never splits a surrogate pair at the start of the visible end") {
            val typed = "a".repeat(LONG_RUN) + HIGH_HALF + LOW_HALF + HIGH_HALF + LOW_HALF

            val frame = named().shownAfter(Key.text(typed), columns = NARROW)

            frame shouldBe listOf(ASKED, "› …aaaaaaaaaaaaaa$HIGH_HALF$LOW_HALF$HIGH_HALF$LOW_HALF")
        }

        test("joins a surrogate pair in the visible end once its second half arrives") {
            val typed = "a".repeat(LONG_RUN) + HIGH_HALF

            val frame = named().shownAfter(Key.text(typed), Key.text(LOW_HALF), columns = NARROW)

            frame shouldBe listOf(ASKED, "› …aaaaaaaaaaaaaaa$HIGH_HALF$LOW_HALF")
        }

        test("never shows the default of a secret") {
            val prompt =
                TextPrompt(question = SECRET_QUESTION, isHidden = true, default = SECRET_DEFAULT, check = { _ -> null })

            shown(prompt.frame(rows = ROWS, columns = WIDE)) shouldBe listOf("? Token  (typing is hidden)", "› ")
            shown(listOf(prompt.summary(SECRET_DEFAULT))) shouldBe listOf("✔ Token · ${SafeText.REDACTED}")
        }

        test("shows the cursor") {
            named().isCursorShown shouldBe true
            secret().isCursorShown shouldBe true
        }
    }

    context("summary") {
        test("shows the answer after the question") {
            shown(listOf(named().summary("my-app"))) shouldBe listOf("✔ Name · my-app")
        }

        test("shows a secret only as the mask") {
            shown(listOf(secret().summary(TYPED_SECRET))) shouldBe listOf("✔ Token · ${SafeText.REDACTED}")
        }

        test("marks a cancelled question") {
            shown(listOf(named().summary(null))) shouldBe listOf("✖ Name")
        }
    }

    context("pressed") {
        test("removes the last code point on a backspace and submits the rest on Enter") {
            named().after(Key.text("ab"), Key.BACKSPACE, Key.ENTER) shouldBe PromptStep.Answered("a")
        }

        test("removes a whole surrogate pair on a backspace") {
            named().after(Key.text("a\uD83D\uDE00"), Key.BACKSPACE, Key.ENTER) shouldBe PromptStep.Answered("a")
        }

        test("joins the halves of a surrogate pair that arrive as two keys") {
            named().after(Key.text("\uD83D"), Key.text("\uDE00"), Key.ENTER) shouldBe
                PromptStep.Answered("\uD83D\uDE00")
        }

        test("keeps an empty input on a backspace") {
            named().after(Key.BACKSPACE, Key.ENTER) shouldBe PromptStep.Answered("")
        }

        test("submits the default on an empty Enter") {
            named(default = "x").after(Key.ENTER) shouldBe PromptStep.Answered("x")
        }

        test("submits what is typed rather than the default") {
            named(default = "x").after(Key.text("y"), Key.ENTER) shouldBe PromptStep.Answered("y")
        }

        test("keeps asking while the answer has a problem") {
            val prompt = named { TOO_SHORT }

            prompt.after(Key.text("ab"), Key.ENTER).shouldBeInstanceOf<PromptStep.Asking<String>>()
        }

        test("checks what is typed, which is empty when nothing is typed") {
            val checked = mutableListOf<String>()
            val prompt = named(default = "x") { input ->
                checked.add(input)
                null
            }

            prompt.after(Key.ENTER)
            prompt.after(Key.text("x"), Key.ENTER)

            checked shouldBe listOf("", "x")
        }

        test("cancels on an interrupt and at the end of input") {
            named().after(Key.INTERRUPT) shouldBe PromptStep.Cancelled
            named().after(Key.text("a"), Key.END_OF_INPUT) shouldBe PromptStep.Cancelled
        }

        test("ignores the arrows") {
            named().after(Key.text("a"), Key.UP, Key.DOWN, Key.ENTER) shouldBe PromptStep.Answered("a")
        }

        test("keeps input up to the longest argument and drops the rest") {
            val typed = "a".repeat(Limits.MAX_ARGUMENT_LENGTH - 1)

            val answer = named().after(Key.text(typed), Key.text("bcd"), Key.ENTER)

            answer shouldBe PromptStep.Answered(typed + "b")
        }

        test("keeps input of exactly the longest argument") {
            val typed = "a".repeat(Limits.MAX_ARGUMENT_LENGTH)

            named().after(Key.text(typed), Key.ENTER) shouldBe PromptStep.Answered(typed)
        }
    }
})
