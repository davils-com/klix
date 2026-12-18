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
package com.davils.klix.testing

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val WIDE: Int = 80
private const val NARROW: Int = 4

private fun linesOf(text: String, columns: Int = WIDE): List<String> {
    val screen = Screen(columns)
    screen.written(text)
    return screen.lines
}

class ScreenTest : FunSpec({
    context("lines") {
        test("starts a new line after a line break") {
            linesOf("ab\ncd") shouldBe listOf("ab", "cd")
        }

        test("overwrites a line that was cleared after a carriage return") {
            linesOf("abc\r\u001B[Kx") shouldBe listOf("x")
        }

        test("erases every line below the cursor after it moved up") {
            linesOf("a\nb\nc\u001B[2A\r\u001B[Jz") shouldBe listOf("z")
        }

        test("wraps a line at the width of the screen") {
            linesOf("abcdef", columns = NARROW) shouldBe listOf("abcd", "ef")
        }

        test("keeps a line that fills the width on its own row") {
            linesOf("abcd\nef", columns = NARROW) shouldBe listOf("abcd", "ef")
        }

        test("drops styles") {
            linesOf("\u001B[31mred\u001B[0m") shouldBe listOf("red")
        }

        test("overwrites only what is written again after a carriage return") {
            linesOf("abc\rx") shouldBe listOf("xbc")
        }

        test("clears a line only from the cursor on") {
            linesOf("abcd\rxy\u001B[K") shouldBe listOf("xy")
        }

        test("moves up one line when the count is left out") {
            linesOf("a\nb\u001B[A\rc") shouldBe listOf("c", "b")
        }

        test("never moves above the first line") {
            linesOf("a\u001B[5A\rb") shouldBe listOf("b")
        }

        test("keeps an empty line between two lines") {
            linesOf("a\n\nb") shouldBe listOf("a", "", "b")
        }

        test("removes trailing spaces and trailing empty lines") {
            linesOf("a  \n  \n") shouldBe listOf("a")
        }

        test("keeps a character outside the basic plane in one column") {
            linesOf("\uD83D\uDE00bcde", columns = NARROW) shouldBe listOf("\uD83D\uDE00bcd", "e")
        }

        test("keeps a lone surrogate as a character of its own") {
            linesOf("\uD83Da\uD83D", columns = NARROW) shouldBe listOf("\uD83Da\uD83D")
        }

        test("ignores control characters other than line breaks") {
            linesOf("a\u0007\tb\u007F") shouldBe listOf("ab")
        }

        test("drops an escape that starts no control sequence") {
            linesOf("a\u001B(b") shouldBe listOf("a(b")
        }

        test("drops an escape that ends the text") {
            linesOf("a\u001B") shouldBe listOf("a")
        }

        test("drops a control sequence that ends with the text") {
            linesOf("a\u001B[31") shouldBe listOf("a")
        }

        test("shows the character that breaks off a control sequence") {
            linesOf("a\u001B[3\nb") shouldBe listOf("a", "b")
        }

        test("shows a letter beyond the final bytes that breaks off a control sequence") {
            linesOf("a\u001B[3ä") shouldBe listOf("aä")
        }

        test("ignores the control sequences it does not know") {
            linesOf("ab\u001B[2J\u001B[1;1H\u001B[2K\u001B[2 qc") shouldBe listOf("abc")
        }
    }

    context("isCursorVisible") {
        test("starts visible") {
            Screen(WIDE).isCursorVisible shouldBe true
        }

        test("hides the cursor and shows it again") {
            val screen = Screen(WIDE)

            screen.written("\u001B[?25l")
            val isVisibleWhileHidden = screen.isCursorVisible
            screen.written("\u001B[?25h")

            isVisibleWhileHidden shouldBe false
            screen.isCursorVisible shouldBe true
        }
    }
})
