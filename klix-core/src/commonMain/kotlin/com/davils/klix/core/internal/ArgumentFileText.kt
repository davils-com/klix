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

private const val COMMENT: Char = '#'
private const val ESCAPE: Char = '\\'
private const val SINGLE_QUOTE: Char = '\''
private const val DOUBLE_QUOTE: Char = '"'
private val whitespace: Set<Char> = setOf(' ', '\t', '\r', '\n')
private const val BYTE_ORDER_MARK: String = "\uFEFF"

internal fun argumentsIn(text: String): List<String>? = ArgumentFileText(text.removePrefix(BYTE_ORDER_MARK)).read()

private class ArgumentFileText(private val text: String) {
    private val found: MutableList<String> = mutableListOf()
    private val word: StringBuilder = StringBuilder()
    private var index: Int = 0
    private var quote: Char? = null
    private var isInWord: Boolean = false
    private var isUnfinished: Boolean = false

    fun read(): List<String>? {
        while (index < text.length) {
            val character = text[index]
            index += 1
            readCharacter(character)
        }
        endWord()
        return found.toList().takeIf { quote == null && !isUnfinished }
    }

    private fun readCharacter(character: Char) {
        val isEscape = character == ESCAPE && quote != SINGLE_QUOTE
        val isMark = quote == null && isMarking(character)
        val isSpecial = isEscape || isMark || character == quote
        if (!isSpecial) return append(character)
        when (character) {
            ESCAPE -> readEscaped()
            SINGLE_QUOTE, DOUBLE_QUOTE -> turnQuote(character)
            COMMENT -> skipLine()
            in whitespace -> endWord()
        }
    }

    private fun isMarking(character: Char): Boolean {
        val isQuote = character == SINGLE_QUOTE || character == DOUBLE_QUOTE
        val isComment = character == COMMENT && !isInWord
        return isQuote || isComment || character in whitespace
    }

    private fun readEscaped() {
        isUnfinished = index >= text.length
        if (isUnfinished) return
        append(text[index])
        index += 1
    }

    private fun turnQuote(character: Char) {
        quote = character.takeIf { quote == null }
        isInWord = true
    }

    private fun append(character: Char) {
        word.append(character)
        isInWord = true
    }

    private fun skipLine() {
        index = text.indexOf('\n', startIndex = index).takeIf { end -> end >= 0 } ?: text.length
    }

    private fun endWord() {
        if (isInWord) found += word.toString()
        word.clear()
        isInWord = false
    }
}
