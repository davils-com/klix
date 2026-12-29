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
package com.davils.klix.core.declaration

import com.davils.klix.core.Message
import com.davils.klix.core.internal.Wording
import com.davils.klix.core.internal.placeholdersOf
import com.davils.klix.core.internal.shown
import com.davils.kore.core.annotation.DavilsDsl

/**
 * Collects the texts of a tool that replace the English ones of klix, inside `wording { }` on its root command.
 *
 * A message without a translation stays English.
 *
 * @since 1.1.0
 */
@DavilsDsl
public class WordingBuilder internal constructor() {
    private val translations: MutableMap<Message, String> = mutableMapOf()
    private val found: MutableList<String> = mutableListOf()

    internal val problems: List<String> get() = found.toList()

    /**
     * Replaces the text of [message].
     *
     * A placeholder [Message.text] does not have is a mistake of the declaration; one that is left out is not, and its
     * value is then not shown.
     *
     * @param message the text to replace.
     * @param text the new text, with the placeholders of [Message.text] in braces.
     * @since 1.1.0
     */
    public fun translate(message: Message, text: String) {
        val unknown = placeholdersOf(text) - placeholdersOf(message.text)
        if (unknown.isNotEmpty()) {
            val names = unknown.joinToString { name -> shown(name) }
            found += "The translation of ${message.name} has the placeholders $names, which the message does not have"
        }
        translations[message] = text
    }

    internal fun build(): Wording = Wording(translations.toMap())
}
