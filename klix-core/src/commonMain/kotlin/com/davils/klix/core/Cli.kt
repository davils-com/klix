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
package com.davils.klix.core

import com.davils.klix.core.declaration.CommandBuilder
import com.davils.klix.core.internal.CommandSpec
import com.davils.klix.core.internal.isCommandName
import com.davils.klix.core.internal.shown

/**
 * A command line program: its root command, its subcommands and their actions, as [cli] declared them.
 *
 * A `Cli` keeps the declaration, not its values. Every execution declares the commands anew, so two executions never
 * share a value and a `Cli` may be executed any number of times.
 *
 * @since 1.0.0
 */
public class Cli internal constructor(
    /**
     * The name of the program, as the user types it, such as `davils`.
     *
     * @since 1.0.0
     */
    public val name: String,
    private val declaration: CommandBuilder.() -> Unit,
) {
    init {
        declare()
    }

    internal fun declare(): CommandSpec {
        val builder = CommandBuilder(listOf(name))
        builder.declaration()
        val declared = builder.build()
        val nameProblems = listOfNotNull(
            "The program name ${shown(name)} is not kebab case, such as \"davils\"".takeUnless { isCommandName(name) },
        )
        val problems = nameProblems + declared.problems
        require(problems.isEmpty()) {
            val listed = problems.joinToString(separator = "\n") { problem -> "- $problem" }
            "The commands of ${shown(name)} are declared wrongly:\n$listed"
        }
        return declared.spec
    }

    override fun toString(): String = "Cli(${shown(name)})"
}
