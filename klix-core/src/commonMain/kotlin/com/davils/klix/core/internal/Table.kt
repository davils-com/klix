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

import com.davils.klix.core.Alignment
import com.davils.klix.core.Style
import com.davils.klix.core.Terminal

private const val COLUMN_GAP: String = "  "
private const val CUT_MARK: String = "…"
private const val LEAST_WIDTH: Int = 4
private const val MOST_ALIGNED: Int = 100

internal class Table(private val columns: List<TableColumn>, private val rows: List<List<String>>) {
    fun writeTo(terminal: Terminal) {
        val natural = columns.mapIndexed { index, column ->
            (rows.map { row -> row[index] } + column.title).maxOf { cell -> shownWidth(cell) }
        }
        val fitting = fitted(natural, terminal.columns).takeIf { terminal.isInteractive }
        val widths = fitting ?: natural.map { width -> width.coerceAtMost(MOST_ALIGNED) }
        val shown = rows.map { row -> cutTo(row, fitting) }
        val header = lineOf(cutTo(columns.map { column -> column.title }, fitting), widths) { text ->
            painted(text = text, styles = listOf(Style.BOLD), isEnabled = terminal.hasStyles)
        }
        terminal.write("$header\n")
        shown.forEach { row -> terminal.write(lineOf(row, widths) { text -> text } + "\n") }
    }

    private fun cutTo(cells: List<String>, widths: List<Int>?): List<String> {
        val limits = widths ?: return cells
        return cells.zip(limits) { cell, width -> cut(cell, width) }
    }

    private fun lineOf(cells: List<String>, widths: List<Int>, styled: (String) -> String): String {
        val shown = cells.mapIndexed { index, cell ->
            aligned(cell = cell, index = index, widths = widths, styled = styled)
        }
        return shown.joinToString(separator = COLUMN_GAP).trimEnd()
    }

    private fun aligned(cell: String, index: Int, widths: List<Int>, styled: (String) -> String): String {
        val padding = " ".repeat((widths[index] - shownWidth(cell)).coerceAtLeast(0))
        val isAtEnd = columns[index].alignment == Alignment.END
        return (padding + styled(cell)).takeIf { isAtEnd } ?: styled(cell) + padding
    }
}

private fun cut(cell: String, width: Int): String {
    if (shownWidth(cell) <= width) return cell
    val end = codePointStarts(cell)[width - 1]
    return cell.substring(startIndex = 0, endIndex = end) + CUT_MARK
}

private fun fitted(natural: List<Int>, columns: Int): List<Int> {
    val available = columns - COLUMN_GAP.length * (natural.size - 1)
    val limit = (natural.max() downTo LEAST_WIDTH).firstOrNull { width ->
        natural.sumOf { found -> found.coerceAtMost(width) } <= available
    } ?: LEAST_WIDTH
    return natural.map { width -> width.coerceAtMost(limit) }
}
