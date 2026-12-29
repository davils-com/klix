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

private const val INDENT: String = "  "
private const val COLUMN_GAP: String = "  "
private const val LEAST_TEXT_WIDTH: Int = 24

internal class HelpLayout(private val columns: Int?) {
    fun paragraph(text: String, indent: String = ""): String? {
        val lines = wrapped(text, width = (columns ?: Int.MAX_VALUE) - indent.length).map { line -> indent + line }
        return lines.joinToString(separator = "\n").takeIf { text.isNotEmpty() }
    }

    fun section(title: String, description: String, entries: List<HelpEntry>): String? {
        if (entries.isEmpty()) return null
        val width = entries.maxOf { entry -> entry.label.length }
        val introduction = listOfNotNull("$title:", paragraph(description, indent = INDENT))
        return (introduction + entries.flatMap { entry -> linesOf(entry, width) }).joinToString(separator = "\n")
    }

    private fun linesOf(entry: HelpEntry, width: Int): List<String> {
        val start = INDENT.length + width + COLUMN_GAP.length
        val available = (columns ?: Int.MAX_VALUE) - start
        val texts = wrapped(entry.text, width = available.takeIf { it >= LEAST_TEXT_WIDTH } ?: Int.MAX_VALUE)
        return texts.mapIndexed { index, text ->
            val label = entry.label.takeIf { index == 0 }.orEmpty()
            "$INDENT${label.padEnd(width)}$COLUMN_GAP$text".trimEnd()
        }
    }
}

internal fun wrapped(text: String, width: Int): List<String> {
    val lines = mutableListOf("")
    text.split(' ').forEach { word ->
        val longer = "${lines.last()} $word".takeIf { lines.last().isNotEmpty() } ?: word
        val isFitting = lines.last().isEmpty() || shownWidth(longer) <= width
        if (isFitting) lines[lines.lastIndex] = longer
        if (!isFitting) lines += word
    }
    return lines.toList()
}
