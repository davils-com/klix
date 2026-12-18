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

private const val VK_UP: Int = 0x26
private const val VK_DOWN: Int = 0x28
private const val NO_CHARACTER: Char = '\u0000'

private val arrowSequences: Map<Int, String> = mapOf(VK_UP to UP_SEQUENCE, VK_DOWN to DOWN_SEQUENCE)

internal fun consoleKeyText(isKeyDown: Boolean, repeatCount: Int, virtualKey: Int, character: Char): String {
    if (!isKeyDown) return ""
    return pressedText(virtualKey, character).repeat(repeatCount.coerceAtLeast(0))
}

private fun pressedText(virtualKey: Int, character: Char): String {
    if (character != NO_CHARACTER) return character.toString()
    return arrowSequences[virtualKey].orEmpty()
}
