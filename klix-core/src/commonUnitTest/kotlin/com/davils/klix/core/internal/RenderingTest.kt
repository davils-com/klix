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

import com.davils.klix.core.Style
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val WIDE: Int = 80
private const val AFTER_PAIR: Int = 3

class RenderingTest : FunSpec({
    context("rendered") {
        test("paints every span in its styles") {
            val spans = listOf(Span("? ", listOf(Style.CYAN)), Span("Name", listOf(Style.BOLD)))

            rendered(spans, columns = WIDE, hasStyles = true) shouldBe "\u001B[36m? \u001B[0m\u001B[1mName\u001B[0m"
        }

        test("leaves the spans plain without styles") {
            val spans = listOf(Span("? ", listOf(Style.CYAN)), Span("Name", listOf(Style.BOLD)))

            rendered(spans, columns = WIDE, hasStyles = false) shouldBe "? Name"
        }

        test("cuts a line one column short of the width and ends it with an ellipsis") {
            rendered(listOf(Span("abcdefghij")), columns = 6, hasStyles = false) shouldBe "abcd…"
        }

        test("keeps a line that fits one column short of the width") {
            rendered(listOf(Span("abcde")), columns = 6, hasStyles = false) shouldBe "abcde"
        }

        test("cuts across spans and drops the spans past the cut") {
            val spans = listOf(Span("ab", listOf(Style.CYAN)), Span("cd", listOf(Style.BOLD)), Span("ef"))

            rendered(spans, columns = 4, hasStyles = true) shouldBe "\u001B[36mab\u001B[0m…"
        }

        test("counts a surrogate pair as one code point and never splits it") {
            rendered(listOf(Span("\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00")), columns = 3, hasStyles = false) shouldBe
                "\uD83D\uDE00…"
        }

        test("escapes a control sequence in a span") {
            val shown = rendered(listOf(Span("a\u001B[2Jb")), columns = WIDE, hasStyles = true)

            shown.any { character -> character == '\u001B' } shouldBe false
        }

        test("shows at least the ellipsis on a terminal one column wide") {
            rendered(listOf(Span("abc")), columns = 1, hasStyles = false) shouldBe "…"
        }
    }

    context("codePointStarts") {
        test("lists where every code point starts") {
            codePointStarts("a\uD83D\uDE00b") shouldBe listOf(0, 1, AFTER_PAIR)
        }

        test("counts a lone surrogate as a code point of its own") {
            codePointStarts("a\uD83D") shouldBe listOf(0, 1)
            codePointStarts("\uDE00\uD83D") shouldBe listOf(0, 1)
        }
    }
})
