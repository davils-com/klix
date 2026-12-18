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

import com.davils.klix.core.internal.ValueDetails
import com.davils.kore.core.annotation.DavilsDsl

/**
 * Describes one argument, option or flag while it is declared in a [CommandBuilder].
 *
 * @param T the type of the value.
 * @since 1.0.0
 */
@DavilsDsl
public class ValueBuilder<T> internal constructor() {
    private var description: String = ""
    private var environmentVariable: String? = null
    private var isSensitive: Boolean = false
    private var isSkippingPrompts: Boolean = false

    /**
     * Sets the text that the help shows next to the value; it is escaped wherever it is shown.
     *
     * @param text the description, a single line.
     * @since 1.0.0
     */
    public fun describedAs(text: String) {
        description = text
    }

    /**
     * Reads the value from the environment variable [variable] when the command line does not give it.
     *
     * The command line always wins. Only options and flags read the environment; an argument that declares a
     * variable is refused when the commands are declared, as is a variable that is not well formed, such as one that
     * starts with a digit, or one that two values of the same command read.
     *
     * @param variable the name of the variable, such as `DAVILS_TOKEN`.
     * @since 1.0.0
     */
    public fun fromEnvironment(variable: String) {
        environmentVariable = variable
    }

    /**
     * Marks the value as sensitive, such as a password or a token.
     *
     * A sensitive value never appears in a message, an error, the help or a `toString`; it is replaced by a mask that
     * reveals neither its length nor its content. Given on the command line while it can also come from the
     * environment, it raises a warning, because other users of the machine can see a command line.
     *
     * @since 1.0.0
     */
    public fun sensitive() {
        isSensitive = true
    }

    /**
     * Makes the flag skip every prompt of its command and of the commands below it, such as `--yes`.
     *
     * When the flag is `true`, from the command line or from its environment variable, `ask`, `secret`, `confirm`,
     * `select` and `multiSelect` of [com.davils.klix.core.RunScope] take their non-interactive answer without
     * asking, as on a terminal that is not interactive. Only a flag may skip prompts; an argument or an option that
     * declares it is refused when the commands are declared.
     *
     * @since 1.1.0
     */
    public fun skipsPrompts() {
        isSkippingPrompts = true
    }

    internal fun details(): ValueDetails = ValueDetails(
        description = description,
        environmentVariable = environmentVariable,
        isSensitive = isSensitive,
        isSkippingPrompts = isSkippingPrompts,
    )
}
