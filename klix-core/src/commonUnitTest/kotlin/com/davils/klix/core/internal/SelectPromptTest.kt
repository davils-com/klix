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

import com.davils.klix.core.fixture.WIDE
import com.davils.klix.core.fixture.after
import com.davils.klix.core.fixture.shown
import com.davils.klix.core.fixture.shownAfter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val ROWS: Int = 24
private const val SHORT_ROWS: Int = 4
private const val TEN: Int = 10
private const val NEAR_END: Int = 8

private val colours: List<String> = listOf("red", "green", "blue")
private val numbers: List<String> = (0 until TEN).map { index -> "c$index" }

private fun colour(cursor: Int = 0): SelectPrompt =
    SelectPrompt(question = "Colour", choices = colours, cursor = cursor)

class SelectPromptTest : FunSpec({
    context("frame") {
        test("shows every choice and marks the one under the cursor") {
            shown(colour(cursor = 1).frame(rows = ROWS, columns = WIDE)) shouldBe
                listOf("? Colour  ↑/↓ enter", "  red", "❯ green", "  blue")
        }

        test("shows the page of the cursor and where it stands when the choices do not fit") {
            val prompt = SelectPrompt(question = "Pick", choices = numbers, cursor = NEAR_END)

            shown(prompt.frame(rows = ROWS, columns = WIDE)) shouldBe
                listOf("? Pick  ↑/↓ enter  9/10", "  c7", "❯ c8", "  c9")
        }

        test("shows the first page in full") {
            val prompt = SelectPrompt(question = "Pick", choices = numbers, cursor = 0)

            prompt.frame(rows = ROWS, columns = WIDE).size shouldBe PAGE_SIZE + 1
        }

        test("fits a frame into a short terminal") {
            val prompt = SelectPrompt(question = "Pick", choices = numbers, cursor = NEAR_END)

            shown(prompt.frame(rows = SHORT_ROWS, columns = WIDE)) shouldBe
                listOf("? Pick  ↑/↓ enter  9/10", "❯ c8", "  c9")
        }

        test("shows one choice on a terminal of two rows") {
            shown(colour(cursor = 2).frame(rows = 2, columns = WIDE)) shouldBe
                listOf("? Colour  ↑/↓ enter  3/3", "❯ blue")
        }

        test("hides the cursor") {
            colour().isCursorShown shouldBe false
        }
    }

    context("summary") {
        test("shows the label of the answer") {
            shown(listOf(colour().summary(1))) shouldBe listOf("✔ Colour · green")
        }

        test("marks a cancelled question") {
            shown(listOf(colour().summary(null))) shouldBe listOf("✖ Colour")
        }
    }

    context("pressed") {
        test("moves up from the first choice to the last") {
            colour().after(Key.UP, Key.ENTER) shouldBe PromptStep.Answered(2)
        }

        test("moves down from the last choice to the first") {
            colour(cursor = 2).after(Key.DOWN, Key.ENTER) shouldBe PromptStep.Answered(0)
        }

        test("answers the index under the cursor on Enter") {
            colour().after(Key.DOWN, Key.ENTER) shouldBe PromptStep.Answered(1)
        }

        test("ignores text and backspace") {
            colour().shownAfter(Key.text("x"), Key.BACKSPACE) shouldBe
                shown(colour().frame(rows = ROWS, columns = WIDE))
        }

        test("cancels on an interrupt and at the end of input") {
            colour().after(Key.INTERRUPT) shouldBe PromptStep.Cancelled
            colour().after(Key.END_OF_INPUT) shouldBe PromptStep.Cancelled
        }
    }

    context("SelectPrompt") {
        test("refuses an empty list of choices") {
            shouldThrow<IllegalArgumentException> { SelectPrompt(question = "Pick", choices = emptyList(), cursor = 0) }
        }

        test("refuses a cursor outside the choices") {
            shouldThrow<IllegalArgumentException> { colour(cursor = colours.size) }
            shouldThrow<IllegalArgumentException> { colour(cursor = -1) }
        }
    }
})
