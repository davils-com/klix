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
@file:OptIn(DavilsInternal::class)

package com.davils.klix.core

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.text.SafeText

private const val SEPARATOR: String = "."
private const val DASH: String = "-"

/**
 * The option a [ValueSource] is asked for: its command and its long name.
 *
 * @since 1.1.0
 */
public class ValueSourceKey internal constructor(command: List<String>, option: String) {
    /**
     * The names of the commands that lead to the option, without the name of the program, as a list that no caller can
     * change; empty for an option of the root command.
     *
     * @since 1.1.0
     */
    public val command: List<String> = command.immutableList()

    /**
     * The long name of the option without its dashes, such as `dry-run` for `--dry-run`.
     *
     * @since 1.1.0
     */
    public val option: String = option.trimStart(DASH.single())

    /**
     * The commands and the option joined with dots, such as `init.template`.
     *
     * @since 1.1.0
     */
    public val dotted: String get() = (command + option).joinToString(SEPARATOR)

    /**
     * Compares two keys by their command and their option.
     *
     * @param other the object to compare with.
     * @return whether [other] is the key of the same option.
     * @since 1.1.0
     */
    override fun equals(other: Any?): Boolean = other is ValueSourceKey && dotted == other.dotted

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 1.1.0
     */
    override fun hashCode(): Int = dotted.hashCode()

    /**
     * Returns the key for a log or an error.
     *
     * @return the text, safe to show.
     * @since 1.1.0
     */
    override fun toString(): String = "ValueSourceKey(${SafeText.quoted(dotted)})"
}
