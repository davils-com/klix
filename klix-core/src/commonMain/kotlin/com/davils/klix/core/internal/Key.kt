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

internal class Key(val kind: KeyKind, val text: String = "") {
    override fun equals(other: Any?): Boolean = other is Key && kind == other.kind && text == other.text

    override fun hashCode(): Int = 31 * kind.hashCode() + text.hashCode()

    override fun toString(): String = "Key(kind=$kind, text=$text)"

    companion object {
        val ENTER: Key = Key(KeyKind.ENTER)
        val BACKSPACE: Key = Key(KeyKind.BACKSPACE)
        val UP: Key = Key(KeyKind.UP)
        val DOWN: Key = Key(KeyKind.DOWN)
        val INTERRUPT: Key = Key(KeyKind.INTERRUPT)
        val END_OF_INPUT: Key = Key(KeyKind.END_OF_INPUT)

        fun text(value: String): Key = Key(KeyKind.TEXT, value)
    }
}
