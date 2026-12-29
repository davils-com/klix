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
import com.davils.klix.core.fixture.executed
import com.davils.klix.core.fixture.hostileTexts
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.property.checkAll

private const val LONG: String = "a-name-that-is-too-long"
private const val NARROW: Int = 20
private const val LINES: Int = 3

private suspend fun written(terminal: RecordingTerminal = RecordingTerminal(), block: TableScope.() -> Unit): String =
    executed(terminal) { run { table(block) } }.stdout

private fun TableScope.files() {
    column("Name")
    column("Size", alignment = Alignment.END)
    row("a.txt", "7")
    row(LONG, "1024")
}

private const val OVERLONG: Int = 500
private const val ALIGNED: Int = 100

class TableTest : FunSpec({
    context("a table") {
        test("aligns its columns") {
            val shown = written { files() }

            shown shouldBe """
                |Name                     Size
                |a.txt                       7
                |a-name-that-is-too-long  1024
                |
            """.trimMargin()
        }

        test("fits an interactive terminal by cutting its widest cells") {
            val shown = written(RecordingTerminal(isInteractive = true, columns = NARROW)) { files() }

            shown shouldBe """
                |Name            Size
                |a.txt              7
                |a-name-that-i…  1024
                |
            """.trimMargin()
        }

        test("keeps a little of every column on a terminal that is too narrow") {
            val shown = written(RecordingTerminal(isInteractive = true, columns = 1)) { files() }

            shown shouldBe """
                |Name  Size
                |a.t…     7
                |a-n…  1024
                |
            """.trimMargin()
        }

        test("paints its headings where there are styles") {
            written(RecordingTerminal(hasStyles = true)) { column("Name") } shouldBe "\u001B[1mName\u001B[0m\n"
        }

        test("keeps a hostile cell in its place") {
            checkAll(hostileTexts) { text ->
                val lines = written {
                    column(text)
                    column("End")
                    row(text, "x")
                }.lines()

                lines shouldHaveSize LINES
                lines.all { line -> isSafeToShow(line) } shouldBe true
            }
        }

        test("holds as many rows and columns as allowed, and not one more") {
            val scope = TableScope()
            repeat(Limits.MAX_TABLE_COLUMNS) { scope.column("x") }
            shouldThrow<IllegalArgumentException> { scope.column("x") }
            val cells = List(Limits.MAX_TABLE_COLUMNS) { "x" }
            repeat(Limits.MAX_TABLE_ROWS) { scope.row(cells) }
            shouldThrow<IllegalArgumentException> { scope.row(cells) }
        }

        test("refuses a row of another width, a late column and no column at all") {
            val scope = TableScope()
            shouldThrow<IllegalArgumentException> { scope.build() }
            scope.column("x")
            shouldThrow<IllegalArgumentException> { scope.row("a", "b") }
            scope.row("a")
            shouldThrow<IllegalArgumentException> { scope.column("y") }
        }
    }

    test("a table that is not cut to a terminal holds every cell whole") {
        val cell = "\uD83D\uDE00".repeat(Limits.MAX_TABLE_ROWS / 2)
        val scope = TableScope()
        val terminal = RecordingTerminal()
        scope.column("x")
        scope.row(cell)

        scope.build().writeTo(terminal)

        terminal.stdout.lines()[1] shouldBe cell
    }

    test("a long cell does not widen every other row") {
        val shown = written {
            column("a")
            column("b")
            row("x".repeat(OVERLONG), "y")
            row("x", "y")
        }

        val lines = shown.lines()
        lines[1] shouldBe "x".repeat(OVERLONG) + "  y"
        lines[2] shouldBe "x".padEnd(ALIGNED) + "  y"
    }
})
