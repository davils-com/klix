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
import com.davils.klix.core.Message
import com.davils.klix.core.internal.Fallbacks
import com.davils.klix.core.internal.LONG_PREFIX
import com.davils.klix.core.internal.PairConverter
import com.davils.klix.core.internal.SwitchConverter
import com.davils.klix.core.internal.ValueKind
import com.davils.klix.core.internal.ValueShape
import com.davils.klix.core.internal.ValueSpec
import com.davils.klix.core.internal.Wording
import com.davils.klix.core.internal.repeatedKey
import com.davils.klix.core.internal.shown
import com.davils.klix.core.internal.textConverter
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.arguments.conversion.Converter
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.core.collection.immutableList

private const val UNNAMED: String = "(unnamed)"

/**
 * The arguments and options of a command that hold more than one text or none at all.
 *
 * Together with the declarations of [CommandBuilder] itself these are all kinds of values klix knows.
 *
 * @since 1.1.0
 */
@DavilsDsl
public sealed class ValueDeclarations {
    internal val values: MutableList<ValueSpec<*, *>> = mutableListOf()

    /**
     * Declares an argument that takes several texts, such as `<file>...`.
     *
     * A command has at most one of them. Required arguments may stand before and after it, such as in
     * `copy <source>... <target>`; they are filled first.
     *
     * @param name the name of the argument, in kebab case; the help shows it as `<name>...`.
     * @param count how many values the argument takes, counted after a `split`; one or more by default, at most
     * [Limits.MAX_REPEATS].
     * @param block the description of the argument.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun arguments(
        name: String,
        count: IntRange = 1..Limits.MAX_REPEATS,
        block: ValueBuilder<String>.() -> Unit = {},
    ): ValueHandle<List<String>> = arguments(name = name, type = textConverter, count = count, block = block)

    /**
     * Declares an argument that takes several texts, each converted by [type].
     *
     * A command has at most one of them. Required arguments may stand before and after it, such as in
     * `copy <source>... <target>`; they are filled first.
     *
     * @param T the type of one value.
     * @param name the name of the argument, in kebab case; the help shows it as `<name>...`.
     * @param type the converter of one text, such as `Converters.int`.
     * @param count how many values the argument takes, counted after a `split`; one or more by default, at most
     * [Limits.MAX_REPEATS].
     * @param block the description of the argument.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun <T : Any> arguments(
        name: String,
        type: Converter<T>,
        count: IntRange = 1..Limits.MAX_REPEATS,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<List<T>> = declare(
        shape = ValueShape(kind = ValueKind.ARGUMENTS, names = listOf(name), count = count),
        type = type,
        block = block,
        collective = { found, wording ->
            miscounted(found = found.size, count = count, name = name, wording = wording)
        },
    ) { found -> found.immutableList() }

    /**
     * Declares a flag that counts how often it is given: `-vvv` is 3.
     *
     * An environment variable or a source gives the number itself.
     *
     * @param names the names of the flag, at least one of them long.
     * @param limit the most often the flag may be given.
     * @param block the description of the flag.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun counted(
        vararg names: String,
        limit: Int = Limits.MAX_REPEATS,
        block: ValueBuilder<Int>.() -> Unit = {},
    ): ValueHandle<Int> = declare(
        shape = ValueShape(kind = ValueKind.COUNTED, names = names.toList(), count = 0..limit),
        type = Converters.int,
        block = block,
        collective = { found, wording ->
            tooOften(found = found.single(), limit = limit, name = displayedOption(names), wording = wording)
        },
    ) { found -> found.singleOrNull() ?: 0 }

    /**
     * Declares an option that takes several texts at once, such as `--size 80 24`.
     *
     * Neither an environment variable nor a source can give it.
     *
     * @param names the names of the option, at least one of them long.
     * @param count how many texts the option takes, at least two.
     * @param block the description of the option.
     * @return the handle of the values, which are `null` when the option is not given.
     * @since 1.1.0
     */
    public fun several(
        vararg names: String,
        count: Int,
        block: ValueBuilder<String>.() -> Unit = {},
    ): ValueHandle<List<String>?> = several(names = names, count = count, type = textConverter, block = block)

    /**
     * Declares an option that takes several texts at once, each converted by [type], such as `--size 80 24`.
     *
     * Neither an environment variable nor a source can give it.
     *
     * @param T the type of one value.
     * @param names the names of the option, at least one of them long.
     * @param count how many texts the option takes, at least two.
     * @param type the converter of one text, such as `Converters.int`.
     * @param block the description of the option.
     * @return the handle of the values, which are `null` when the option is not given.
     * @since 1.1.0
     */
    public fun <T : Any> several(
        vararg names: String,
        count: Int,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<List<T>?> = declare(
        shape = ValueShape(kind = ValueKind.SEVERAL, names = names.toList(), count = count..count),
        type = type,
        block = block,
    ) { found -> found.takeIf { it.isNotEmpty() }?.immutableList() }

    /**
     * Declares an option that may be repeated and whose equal values count once.
     *
     * @param T the type of one value.
     * @param names the names of the option, at least one of them long.
     * @param type the converter of one text, such as `Converters.int`.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun <T : Any> unique(
        vararg names: String,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<Set<T>> = declare(
        shape = ValueShape(kind = ValueKind.MULTIPLE, names = names.toList()),
        type = type,
        block = block,
    ) { found -> buildSet { addAll(found) } }

    /**
     * Declares an option that may be repeated and takes a pair of texts: `--define key=value`.
     *
     * @param names the names of the option, at least one of them long.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun pairs(
        vararg names: String,
        block: ValueBuilder<Pair<String, String>>.() -> Unit = {},
    ): ValueHandle<Map<String, String>> = pairs(names = names, type = textConverter, block = block)

    /**
     * Declares an option that may be repeated and takes a pair of a key and a value [type] converts:
     * `--limit memory=512`.
     *
     * The first equals sign separates the two. A key without a value, an empty key and a key that is given twice are
     * problems of the command line.
     *
     * @param T the type of the value of a pair.
     * @param names the names of the option, at least one of them long.
     * @param type the converter of the value of a pair, such as `Converters.int`.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun <T : Any> pairs(
        vararg names: String,
        type: Converter<T>,
        block: ValueBuilder<Pair<String, T>>.() -> Unit = {},
    ): ValueHandle<Map<String, T>> = declare(
        shape = ValueShape(kind = ValueKind.PAIRS, names = names.toList()),
        type = PairConverter(type),
        block = block,
        collective = { found, wording -> repeatedKey(found, displayedOption(names), wording) },
    ) { found -> buildMap { putAll(found) } }

    /**
     * Declares flags of which each stands for one value: `--small` or `--large`.
     *
     * Two of them on one command line are a problem. An environment variable or a source gives the name of the flag
     * without its dashes, such as `large`.
     *
     * @param T the type of the value.
     * @param choices the long names of the flags and the value of each.
     * @param block the description of the flags.
     * @return the handle of the value, which is `null` when none of the flags is given.
     * @since 1.1.0
     */
    public fun <T : Any> oneOf(
        vararg choices: Pair<String, T>,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<T?> = declare(
        shape = ValueShape(kind = ValueKind.CHOSEN, names = choices.map { [name, _] -> name }),
        type = SwitchConverter(choices.toMap()),
        block = block,
    ) { found -> found.singleOrNull() }

    /**
     * Declares flags of which each stands for one value, `--small` or `--large`, and the value without any of them.
     *
     * Two of them on one command line are a problem. An environment variable or a source gives the name of the flag
     * without its dashes, such as `large`.
     *
     * @param T the type of the value.
     * @param choices the long names of the flags and the value of each.
     * @param default the value when none of the flags is given.
     * @param block the description of the flags.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun <T : Any> oneOf(
        vararg choices: Pair<String, T>,
        default: T,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<T> = declare(
        shape = ValueShape(kind = ValueKind.CHOSEN, names = choices.map { [name, _] -> name }),
        type = SwitchConverter(choices.toMap()),
        fallbacks = Fallbacks(default = default),
        block = block,
    ) { found -> found.single() }

    /**
     * Declares an option whose default is computed when the option is not given.
     *
     * @param names the names of the option, at least one of them long.
     * @param default computes the default. It may read the other values of the command and of its parents, except
     * another derived one declared after it, and runs before the action, only when nothing gives the option.
     * @param shownDefault what the help shows as the default, `null` for nothing.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun derived(
        vararg names: String,
        default: () -> String,
        shownDefault: String? = null,
        block: ValueBuilder<String>.() -> Unit = {},
    ): ValueHandle<String> =
        derived(names = names, default = default, type = textConverter, shownDefault = shownDefault, block = block)

    /**
     * Declares an option whose text [type] converts and whose default is computed when the option is not given.
     *
     * @param T the type of the value.
     * @param names the names of the option, at least one of them long.
     * @param default computes the default. It may read the other values of the command and of its parents, except
     * another derived one declared after it, and runs before the action, only when nothing gives the option.
     * @param type the converter of the text, such as `Converters.int`.
     * @param shownDefault what the help shows as the default, `null` for nothing.
     * @param block the description of the option.
     * @return the handle of the value.
     * @since 1.1.0
     */
    public fun <T : Any> derived(
        vararg names: String,
        default: () -> T,
        type: Converter<T>,
        shownDefault: String? = null,
        block: ValueBuilder<T>.() -> Unit = {},
    ): ValueHandle<T> = declare(
        shape = ValueShape(kind = ValueKind.DERIVED, names = names.toList()),
        type = type,
        fallbacks = Fallbacks(derivation = default, shownDefault = shownDefault),
        block = block,
    ) { found -> found.single() }

    internal fun <T : Any, R> declare(
        shape: ValueShape,
        type: Converter<T>,
        block: ValueBuilder<T>.() -> Unit,
        fallbacks: Fallbacks<T> = Fallbacks(),
        collective: (List<T>, Wording) -> String? = { _, _ -> null },
        shaping: (List<T>) -> R,
    ): ValueHandle<R> {
        val builder = ValueBuilder<T>()
        builder.block()
        val handle = ValueHandle<R>(displayNameOf(shape))
        values += ValueSpec(
            shape = shape,
            converter = type,
            fallbacks = fallbacks.with(implied = builder.impliedValue()),
            rules = builder.rules(collective),
            details = builder.details(),
            handle = handle,
            shaping = shaping,
        )
        return handle
    }
}

private fun displayNameOf(shape: ValueShape): String {
    if (shape.kind.isArgument) return "<${shape.names.single()}>"
    return displayedOption(shape.names.toTypedArray())
}

private fun displayedOption(names: Array<out String>): String =
    names.firstOrNull { name -> name.startsWith(LONG_PREFIX) } ?: names.firstOrNull() ?: UNNAMED

private fun miscounted(found: Int, count: IntRange, name: String, wording: Wording): String? {
    val argument = "argument" to shown("<$name>")
    val tooFew = wording.text(Message.TOO_FEW_ARGUMENTS, argument, "count" to count.first)
    val tooMany = wording.text(Message.TOO_MANY_ARGUMENT_VALUES, argument, "count" to count.last)
    return tooFew.takeIf { found < count.first } ?: tooMany.takeIf { found > count.last }
}

private fun tooOften(found: Int, limit: Int, name: String, wording: Wording): String? = wording
    .text(Message.GIVEN_TOO_OFTEN, "option" to shown(name), "limit" to limit)
    .takeIf { found !in 0..limit }
