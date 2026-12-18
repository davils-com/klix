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
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val ROWS: Int = 24

private fun proceed(default: Boolean): ConfirmPrompt = ConfirmPrompt(question = "Proceed?", default = default)

class ConfirmPromptTest : FunSpec({
    context("frame") {
        test("shows yes as the default in capitals") {
            shown(proceed(default = true).frame(rows = ROWS, columns = WIDE)) shouldBe listOf("? Proceed? (Y/n)")
        }

        test("shows no as the default in capitals") {
            shown(proceed(default = false).frame(rows = ROWS, columns = WIDE)) shouldBe listOf("? Proceed? (y/N)")
        }

        test("hides the cursor") {
            proceed(default = true).isCursorShown shouldBe false
        }
    }

    context("summary") {
        test("shows yes and no") {
            shown(listOf(proceed(default = true).summary(true))) shouldBe listOf("✔ Proceed? · yes")
            shown(listOf(proceed(default = true).summary(false))) shouldBe listOf("✔ Proceed? · no")
        }

        test("marks a cancelled question") {
            shown(listOf(proceed(default = true).summary(null))) shouldBe listOf("✖ Proceed?")
        }
    }

    context("pressed") {
        test("answers yes on y and Y") {
            proceed(default = false).after(Key.text("y")) shouldBe PromptStep.Answered(true)
            proceed(default = false).after(Key.text("Y")) shouldBe PromptStep.Answered(true)
        }

        test("answers no on n and N") {
            proceed(default = true).after(Key.text("n")) shouldBe PromptStep.Answered(false)
            proceed(default = true).after(Key.text("N")) shouldBe PromptStep.Answered(false)
        }

        test("answers the default on Enter") {
            proceed(default = true).after(Key.ENTER) shouldBe PromptStep.Answered(true)
            proceed(default = false).after(Key.ENTER) shouldBe PromptStep.Answered(false)
        }

        test("ignores every other key") {
            val prompt = proceed(default = true)

            prompt.after(Key.text("x")).shouldBeInstanceOf<PromptStep.Asking<Boolean>>()
            prompt.after(Key.text("yes")).shouldBeInstanceOf<PromptStep.Asking<Boolean>>()
            prompt.after(Key.UP, Key.DOWN, Key.BACKSPACE).shouldBeInstanceOf<PromptStep.Asking<Boolean>>()
        }

        test("cancels on an interrupt and at the end of input") {
            proceed(default = true).after(Key.INTERRUPT) shouldBe PromptStep.Cancelled
            proceed(default = true).after(Key.END_OF_INPUT) shouldBe PromptStep.Cancelled
        }
    }
})
