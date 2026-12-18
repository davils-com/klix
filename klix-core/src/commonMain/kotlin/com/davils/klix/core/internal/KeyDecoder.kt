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

internal const val UP_SEQUENCE: String = "\u001B[A"
internal const val DOWN_SEQUENCE: String = "\u001B[B"

private const val ESCAPE: Char = '\u001B'
private const val INCOMPLETE: Int = -1
private const val CONTROL_INTRODUCER_LENGTH: Int = 2
private const val SINGLE_SHIFT_LENGTH: Int = 3
private const val MAX_UNFINISHED_LENGTH: Int = 16
private const val LAST_C0_CONTROL: Char = '\u001F'
private const val FIRST_DROPPED_DELETE_RANGE: Char = '\u007F'
private const val LAST_C1_CONTROL: Char = '\u009F'

private val parameterBytes: CharRange = '\u0030'..'\u003F'
private val intermediateBytes: CharRange = '\u0020'..'\u002F'
private val finalBytes: CharRange = '\u0040'..'\u007E'

private val sequenceEnds: Map<Char, (String, Int) -> Int> =
    mapOf('[' to ::controlSequenceEnd, 'O' to ::singleShiftEnd)

private val sequenceKeys: Map<String, Key> = mapOf(
    UP_SEQUENCE to Key.UP,
    "\u001BOA" to Key.UP,
    DOWN_SEQUENCE to Key.DOWN,
    "\u001BOB" to Key.DOWN,
)

private val characterKeys: Map<Char, Key> = mapOf(
    '\r' to Key.ENTER,
    '\n' to Key.ENTER,
    '\u007F' to Key.BACKSPACE,
    '\b' to Key.BACKSPACE,
    '\u0003' to Key.INTERRUPT,
    '\u0004' to Key.END_OF_INPUT,
)

internal class KeyDecoder {
    private var unfinished: String = ""

    fun decoded(chunk: String): List<Key> {
        val input = unfinished + chunk
        val keys = mutableListOf<Key>()
        val text = StringBuilder()
        var index = 0
        unfinished = ""
        while (index < input.length) {
            val end = tokenEnd(input, index)
            if (end == INCOMPLETE) {
                unfinished = retained(input.substring(index))
                break
            }
            val key = keyOf(input.substring(startIndex = index, endIndex = end))
            key?.let { decoded -> appendTo(keys = keys, text = text, key = decoded) }
            index = end
        }
        flushText(keys = keys, text = text)
        return keys
    }
}

private fun appendTo(keys: MutableList<Key>, text: StringBuilder, key: Key) {
    if (key.kind == KeyKind.TEXT) {
        text.append(key.text)
        return
    }
    flushText(keys = keys, text = text)
    keys.add(key)
}

private fun flushText(keys: MutableList<Key>, text: StringBuilder) {
    if (text.isEmpty()) return
    keys.add(Key.text(text.toString()))
    text.clear()
}

private fun retained(part: String): String = part.takeIf { it.length <= MAX_UNFINISHED_LENGTH }.orEmpty()

private fun tokenEnd(input: String, start: Int): Int {
    if (input[start] != ESCAPE) return start + 1
    return escapeEnd(input, start)
}

private fun escapeEnd(input: String, start: Int): Int {
    if (start + 1 == input.length) return INCOMPLETE
    return introducedEnd(input, start)
}

private fun introducedEnd(input: String, start: Int): Int {
    val sequenceEnd = sequenceEnds[input[start + 1]]
    if (sequenceEnd == null) return start + 1
    return sequenceEnd(input, start)
}

private fun singleShiftEnd(input: String, start: Int): Int {
    if (start + SINGLE_SHIFT_LENGTH > input.length) return INCOMPLETE
    return start + SINGLE_SHIFT_LENGTH
}

private fun controlSequenceEnd(input: String, start: Int): Int {
    var index = start + CONTROL_INTRODUCER_LENGTH
    while (index < input.length && input[index] in parameterBytes) index++
    while (index < input.length && input[index] in intermediateBytes) index++
    if (index == input.length) return INCOMPLETE
    return afterFinalByte(input, index)
}

private fun afterFinalByte(input: String, index: Int): Int {
    if (input[index] in finalBytes) return index + 1
    return index
}

private fun keyOf(token: String): Key? {
    if (token.length > 1) return sequenceKeys[token]
    return keyOfCharacter(token[0])
}

private fun keyOfCharacter(character: Char): Key? = characterKeys[character] ?: textKeyOf(character)

private fun textKeyOf(character: Char): Key? {
    if (isDropped(character)) return null
    return Key.text(character.toString())
}

private fun isDropped(character: Char): Boolean =
    character <= LAST_C0_CONTROL || character in FIRST_DROPPED_DELETE_RANGE..LAST_C1_CONTROL
