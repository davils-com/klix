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

package com.davils.klix.core.declaration

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * A section of options in the help of a command, declared with [CommandDeclarations.group].
 *
 * @property title the heading of the section.
 * @property description the text below the heading, empty for none.
 * @since 1.1.0
 */
public class OptionGroup internal constructor(public val title: String, public val description: String) {
    /**
     * Returns the group for a log or an error.
     *
     * @return the text, safe to show.
     * @since 1.1.0
     */
    override fun toString(): String = "OptionGroup(${SafeText.quoted(title)})"
}
