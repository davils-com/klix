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
private const val QUESTION: String = "Tools"

private val tools: List<String> = listOf("lint", "test", "docs")

private fun picked(chosen: Set<Int> = emptySet()): MultiSelectPrompt =
    MultiSelectPrompt(question = QUESTION, choices = tools, chosen = chosen)

class MultiSelectPromptTest : FunSpec({
    context("frame") {
        test("shows every choice with its mark and the cursor") {
            shown(picked(chosen = setOf(1)).frame(rows = ROWS, columns = WIDE)) shouldBe listOf(
                "? Tools  ↑/↓ space enter",
                "❯ ◯ lint",
                "  ◉ test",
                "  ◯ docs",
            )
        }

        test("marks both choices that were toggled") {
            val frame = picked().shownAfter(Key.text(" "), Key.DOWN, Key.text(" "))

            frame shouldBe listOf("? Tools  ↑/↓ space enter", "  ◉ lint", "❯ ◉ test", "  ◯ docs")
        }

        test("shows the page of the cursor and where it stands when the choices do not fit") {
            val prompt = MultiSelectPrompt(question = QUESTION, choices = tools, cursor = 2, chosen = setOf(2))

            shown(prompt.frame(rows = SHORT_ROWS, columns = WIDE)) shouldBe
                listOf("? Tools  ↑/↓ space enter  3/3", "❯ ◉ docs")
        }

        test("hides the cursor") {
            picked().isCursorShown shouldBe false
        }
    }

    context("summary") {
        test("shows the labels of the answer") {
            shown(listOf(picked().summary(listOf(0, 2)))) shouldBe listOf("✔ Tools · lint, docs")
        }

        test("shows none for an empty answer") {
            shown(listOf(picked().summary(emptyList()))) shouldBe listOf("✔ Tools · none")
        }

        test("marks a cancelled question") {
            shown(listOf(picked().summary(null))) shouldBe listOf("✖ Tools")
        }
    }

    context("pressed") {
        test("answers the toggled choices in order") {
            picked().after(Key.text(" "), Key.DOWN, Key.text(" "), Key.ENTER) shouldBe PromptStep.Answered(listOf(0, 1))
        }

        test("answers in the order of the choices whatever the order of toggling") {
            picked().after(Key.UP, Key.text(" "), Key.UP, Key.UP, Key.text(" "), Key.ENTER) shouldBe
                PromptStep.Answered(listOf(0, 2))
        }

        test("untoggles a chosen choice") {
            picked(chosen = setOf(0)).after(Key.text(" "), Key.ENTER) shouldBe PromptStep.Answered(emptyList())
        }

        test("wraps around at both ends") {
            picked().after(Key.UP, Key.DOWN, Key.DOWN, Key.text(" "), Key.ENTER) shouldBe
                PromptStep.Answered(listOf(1))
        }

        test("ignores other text and backspace") {
            picked().after(Key.text("x"), Key.text("  "), Key.BACKSPACE, Key.ENTER) shouldBe
                PromptStep.Answered(emptyList())
        }

        test("cancels on an interrupt and at the end of input") {
            picked().after(Key.INTERRUPT) shouldBe PromptStep.Cancelled
            picked().after(Key.END_OF_INPUT) shouldBe PromptStep.Cancelled
        }
    }

    context("MultiSelectPrompt") {
        test("refuses an empty list of choices") {
            shouldThrow<IllegalArgumentException> {
                MultiSelectPrompt(question = QUESTION, choices = emptyList(), chosen = emptySet())
            }
        }

        test("refuses a cursor or a chosen index outside the choices") {
            shouldThrow<IllegalArgumentException> {
                MultiSelectPrompt(question = QUESTION, choices = tools, cursor = tools.size, chosen = emptySet())
            }
            shouldThrow<IllegalArgumentException> { picked(chosen = setOf(tools.size)) }
        }
    }
})
