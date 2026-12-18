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

private const val ESCAPE: Char = '\u001B'
private const val CONTROL_SEQUENCE_INTRODUCER: Char = '['
private const val LINE_FEED: String = "\n"
private const val CARRIAGE_RETURN: String = "\r"
private const val BLANK: String = " "
private const val BLANK_CHARACTER: Char = ' '
private const val CURSOR_UP: Char = 'A'
private const val HIDE_CURSOR: String = "?25l"
private const val SHOW_CURSOR: String = "?25h"

private val eraseBelow: Set<String> = setOf("J", "0J")
private val eraseLineEnd: Set<String> = setOf("K", "0K")
private val parameterBytes: CharRange = '\u0030'..'\u003F'
private val intermediateBytes: CharRange = '\u0020'..'\u002F'
private val finalBytes: CharRange = '\u0040'..'\u007E'

internal class Screen(private val columns: Int) {
    private val rows: MutableList<MutableList<String>> = mutableListOf()
    private var row: Int = 0
    private var column: Int = 0

    var isCursorVisible: Boolean = true
        private set

    val lines: List<String>
        get() {
            val trimmed = rows.map { cells -> cells.joinToString(separator = "").trimEnd(BLANK_CHARACTER) }
            return trimmed.dropLastWhile { line -> line.isEmpty() }
        }

    fun written(text: String) {
        var index = 0
        while (index < text.length) index = afterToken(text, index)
    }

    private fun afterToken(text: String, start: Int): Int {
        if (text[start] == ESCAPE) return afterEscape(text, start + 1)
        val cell = cellAt(text, start)
        shown(cell)
        return start + cell.length
    }

    private fun afterEscape(text: String, start: Int): Int {
        if (text.getOrNull(start) != CONTROL_SEQUENCE_INTRODUCER) return start
        return afterControlSequence(text, start + 1)
    }

    private fun afterControlSequence(text: String, start: Int): Int {
        var end = start
        while (end < text.length && text[end] in parameterBytes) end++
        while (end < text.length && text[end] in intermediateBytes) end++
        val final = text.getOrNull(end)?.takeIf { character -> character in finalBytes } ?: return end
        controlled(parameters = text.substring(startIndex = start, endIndex = end), final = final)
        return end + 1
    }

    private fun controlled(parameters: String, final: Char) {
        val sequence = parameters + final
        when {
            final == CURSOR_UP -> movedUp(parameters)
            sequence in eraseBelow -> erasedBelow()
            sequence in eraseLineEnd -> erasedLineEnd()
            sequence == HIDE_CURSOR -> isCursorVisible = false
            sequence == SHOW_CURSOR -> isCursorVisible = true
        }
    }

    private fun shown(cell: String) {
        when (cell) {
            LINE_FEED -> lineFed()
            CARRIAGE_RETURN -> column = 0
        }
        if (!cell.first().isISOControl()) printed(cell)
    }

    private fun printed(cell: String) {
        if (column >= columns) lineFed()
        val cells = rowAt(row)
        while (cells.size <= column) cells.add(BLANK)
        cells[column] = cell
        column += 1
    }

    private fun lineFed() {
        row += 1
        column = 0
    }

    private fun movedUp(parameters: String) {
        val count = parameters.toIntOrNull() ?: 1
        row = (row - count.coerceAtLeast(1)).coerceAtLeast(0)
        column = column.coerceAtMost(columns - 1)
    }

    private fun erasedBelow() {
        erasedLineEnd()
        rows.subList(fromIndex = row + 1, toIndex = rows.size).clear()
    }

    private fun erasedLineEnd() {
        val cells = rowAt(row)
        cells.subList(fromIndex = column.coerceAtMost(cells.size), toIndex = cells.size).clear()
    }

    private fun rowAt(index: Int): MutableList<String> {
        while (rows.size <= index) rows.add(mutableListOf())
        return rows[index]
    }
}

private fun cellAt(text: String, start: Int): String {
    val isPair = text[start].isHighSurrogate() && text.getOrNull(start + 1)?.isLowSurrogate() == true
    if (isPair) return text.substring(startIndex = start, endIndex = start + 2)
    return text[start].toString()
}
