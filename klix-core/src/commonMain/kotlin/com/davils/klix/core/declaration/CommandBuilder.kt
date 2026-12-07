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

import com.davils.klix.core.Limits
import com.davils.klix.core.RunScope
import com.davils.klix.core.internal.CommandSpec
import com.davils.klix.core.internal.Declared
import com.davils.klix.core.internal.LONG_PREFIX
import com.davils.klix.core.internal.ValueKind
import com.davils.klix.core.internal.ValueSpec
import com.davils.klix.core.internal.commandLabel
import com.davils.klix.core.internal.commandNameProblem
import com.davils.klix.core.internal.commandProblems
import com.davils.klix.core.internal.textConverter
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.arguments.conversion.Converter
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.core.collection.immutableList

private const val UNNAMED: String = "(unnamed)"

/**
 * Declares a command: its description, its arguments, options and flags, its subcommands and its action.
 *
 * Every function that declares a value returns a [ValueHandle], which the action reads as a delegated property:
 * `val name by argument("name")`. A long option name is `--` followed by kebab case, such as `--dry-run`, a short one
 * `-` followed by one ASCII letter or digit, such as `-n`; every option has at least one long name. `--help` and `-h`
 * are reserved on every command, and `--version` on the root command when it declares a [version].
 *
 * A command either has subcommands or arguments, never both, and a command without subcommands has an action. What
 * breaks these rules is collected while the commands are declared and refused at once by [com.davils.klix.core.cli].
 *
 * @since 1.0.0
 */
@DavilsDsl
public class CommandBuilder internal constructor(private val path: List<String>) {
    /**
     * The sentence that describes the command in the help; empty by default.
     *
     * @since 1.0.0
     */
    public var description: String = ""

    /**
     * The version that `--version` shows; only the root command may declare one, and without one there is no
     * `--version`.
     *
     * @since 1.0.0
     */
    public var version: String? = null

    private val values: MutableList<ValueSpec<*, *>> = mutableListOf()
    private val subcommands: MutableList<Declared> = mutableListOf()
    private val problems: MutableList<String> = mutableListOf()
    private var action: (suspend RunScope.() -> Unit)? = null
    private var actionCount: Int = 0

    /**
     * Declares the subcommand [name], such as `init` in `davils init`, and declares it with [block].
     *
     * @param name the name of the subcommand, in kebab case.
     * @param block the declaration of the subcommand.
     * @since 1.0.0
     */
    public fun command(name: String, block: CommandBuilder.() -> Unit) {
        val label = commandLabel(path)
        commandNameProblem(label, name)?.let { problem -> problems += problem }
        if (path.size > Limits.MAX_COMMAND_DEPTH) {
            problems += "Command $label nests its subcommands too deep, more than ${Limits.MAX_COMMAND_DEPTH} levels"
            return
        }
        val child = CommandBuilder(path + name)
        child.block()
        subcommands += child.build()
    }

    /**
     * Declares a required argument of text.
     *
     * @param name the name of the argument, in kebab case; the help shows it as `<name>`.
     * @param block the description of the argument.
     * @return the handle of the value.
     * @since 1.0.0
     */
    public fun argument(name: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<String> =
        argument(name = name, type = textConverter, block = block)

    /**
     * Declares a required argument whose text [type] converts.
     *
     * @param T the type of the value.
     * @param name the name of the argument, in kebab case; the help shows it as `<name>`.
     * @param type the converter of the text, such as `Converters.int`.
     * @param block the description of the argument.
     * @return the handle of the value.
     * @since 1.0.0
     */
    public fun <T : Any> argument(
        name: String,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<T> = declare(
        kind = ValueKind.ARGUMENT,
        names = listOf(name),
        type = type,
        default = null,
        block = block,
    ) { found -> found.single() }

    /**
     * Declares an argument that may be left out, after every required argument.
     *
     * @param T the type of the value.
     * @param name the name of the argument, in kebab case; the help shows it as `[<name>]`.
     * @param type the converter of the text, such as `Converters.int`.
     * @param block the description of the argument.
     * @return the handle of the value, which is `null` when the argument is left out.
     * @since 1.0.0
     */
    public fun <T : Any> optionalArgument(
        name: String,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<T?> = declare(
        kind = ValueKind.OPTIONAL_ARGUMENT,
        names = listOf(name),
        type = type,
        default = null,
        block = block,
    ) { found -> found.singleOrNull() }

    /**
     * Declares an option of text that must be given, on the command line or through its environment variable.
     *
     * @param names the names of the option, such as `--name` and `-n`.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.0.0
     */
    public fun required(vararg names: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<String> =
        required(names = names, type = textConverter, block = block)

    /**
     * Declares an option that must be given, on the command line or through its environment variable.
     *
     * @param T the type of the value.
     * @param names the names of the option, such as `--port` and `-p`.
     * @param type the converter of the text, such as `Converters.int`.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.0.0
     */
    public fun <T : Any> required(
        vararg names: String,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<T> = declare(
        kind = ValueKind.REQUIRED,
        names = names.toList(),
        type = type,
        default = null,
        block = block,
    ) { found -> found.single() }

    /**
     * Declares an option of text with a default that applies when neither the command line nor the environment gives
     * it.
     *
     * @param names the names of the option, such as `--host`.
     * @param default the value when the option is not given.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.0.0
     */
    public fun defaulted(
        vararg names: String,
        default: String,
        block: ValueBuilder<String>.() -> Unit = {},
    ): ValueHandle<String> = defaulted(names = names, default = default, type = textConverter, block = block)

    /**
     * Declares an option with a default that applies when neither the command line nor the environment gives it.
     *
     * @param T the type of the value.
     * @param names the names of the option, such as `--template` and `-t`.
     * @param default the value when the option is not given; the help shows it unless the option is sensitive.
     * @param type the converter of the text, such as `Converters.choice("library", "service")`.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.0.0
     */
    public fun <T : Any> defaulted(
        vararg names: String,
        default: T,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<T> = declare(
        kind = ValueKind.DEFAULTED,
        names = names.toList(),
        type = type,
        default = default,
        block = block,
    ) { found -> found.single() }

    /**
     * Declares an option of text that may be left out.
     *
     * @param names the names of the option, such as `--token`.
     * @param block the description of the option.
     * @return the handle of the value, which is `null` when the option is not given.
     * @since 1.0.0
     */
    public fun optional(vararg names: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<String?> =
        optional(names = names, type = textConverter, block = block)

    /**
     * Declares an option that may be left out.
     *
     * @param T the type of the value.
     * @param names the names of the option, such as `--timeout`.
     * @param type the converter of the text, such as `Converters.duration()`.
     * @param block the description of the option.
     * @return the handle of the value, which is `null` when the option is not given.
     * @since 1.0.0
     */
    public fun <T : Any> optional(
        vararg names: String,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<T?> = declare(
        kind = ValueKind.OPTIONAL,
        names = names.toList(),
        type = type,
        default = null,
        block = block,
    ) { found -> found.singleOrNull() }

    /**
     * Declares an option of text that may be given any number of times.
     *
     * @param names the names of the option, such as `--feature`.
     * @param block the description of the option.
     * @return the handle of the values, in the order they were given, as a list no caller can change.
     * @since 1.0.0
     */
    public fun multiple(vararg names: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<List<String>> =
        multiple(names = names, type = textConverter, block = block)

    /**
     * Declares an option that may be given any number of times, up to [Limits.MAX_REPEATS].
     *
     * @param T the type of the values.
     * @param names the names of the option, such as `--tag`.
     * @param type the converter of the text of each value.
     * @param block the description of the option.
     * @return the handle of the values, in the order they were given, as a list no caller can change.
     * @since 1.0.0
     */
    public fun <T : Any> multiple(
        vararg names: String,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<List<T>> = declare(
        kind = ValueKind.MULTIPLE,
        names = names.toList(),
        type = type,
        default = null,
        block = block,
    ) { found -> found.immutableList() }

    /**
     * Declares a flag, which is `true` when it is given and `false` otherwise.
     *
     * A flag given more than once stays `true`. Read from its environment variable, the text is converted like
     * `Converters.boolean`.
     *
     * @param names the names of the flag, such as `--yes` and `-y`.
     * @param block the description of the flag.
     * @return the handle of the value.
     * @since 1.0.0
     */
    public fun flag(vararg names: String, block: ValueBuilder<Boolean>.() -> Unit = {}): ValueHandle<Boolean> = declare(
        kind = ValueKind.FLAG,
        names = names.toList(),
        type = Converters.boolean,
        default = false,
        block = block,
    ) { found -> found.single() }

    /**
     * Declares the action of the command, which runs once its command line was read.
     *
     * @param action the action; it ends normally for success and reports an expected failure with
     * [RunScope.fail].
     * @since 1.0.0
     */
    public fun run(action: suspend RunScope.() -> Unit) {
        this.action = action
        actionCount += 1
    }

    internal fun build(): Declared {
        val children = subcommands.map { declared -> declared.spec }
        val spec = CommandSpec(
            path = path,
            description = description,
            version = version,
            values = values.immutableList(),
            subcommands = children.immutableList(),
            action = action,
        )
        val found = commandProblems(
            path = path,
            version = version,
            values = values,
            subcommands = children,
            actionCount = actionCount,
        )
        val own = problems + found
        return Declared(spec = spec, problems = own + subcommands.flatMap { declared -> declared.problems })
    }

    private fun <T : Any, R> declare(
        kind: ValueKind,
        names: List<String>,
        type: Converter<T>,
        default: T?,
        block: ValueBuilder<T>.() -> Unit,
        shaping: (List<T>) -> R,
    ): ValueHandle<R> {
        val builder = ValueBuilder<T>()
        builder.block()
        val handle = ValueHandle<R>(displayNameOf(kind, names))
        values += ValueSpec(
            kind = kind,
            names = names.immutableList(),
            converter = type,
            default = default,
            details = builder.details(),
            handle = handle,
            shaping = shaping,
        )
        return handle
    }

    private fun displayNameOf(kind: ValueKind, names: List<String>): String {
        if (kind.isArgument) return "<${names.single()}>"
        return names.firstOrNull { name -> name.startsWith(LONG_PREFIX) } ?: names.firstOrNull() ?: UNNAMED
    }
}
