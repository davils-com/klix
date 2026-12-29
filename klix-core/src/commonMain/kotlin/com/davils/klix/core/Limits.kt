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

import com.davils.kore.core.Limits as KoreLimits

/**
 * The limits that every command line of klix checks before it does work that grows with its input.
 *
 * An input beyond a limit is refused with a usage error and the exit code [CommandExitCodes.USAGE]; nothing is
 * shortened silently. Where kore's [com.davils.kore.core.arguments.Parameters] bound the same quantity, the limit is
 * the same as kore's, from [com.davils.kore.core.Limits].
 *
 * @since 1.0.0
 */
public object Limits {
    /**
     * The most arguments a command line may have, the name of the program not counted.
     *
     * @since 1.0.0
     */
    public const val MAX_ARGUMENTS: Int = KoreLimits.MAX_ARGUMENTS

    /**
     * The most UTF-16 code units of a single argument.
     *
     * @since 1.0.0
     */
    public const val MAX_ARGUMENT_LENGTH: Int = KoreLimits.MAX_ARGUMENT_LENGTH

    /**
     * The most times a single option may be given on one command line.
     *
     * @since 1.0.0
     */
    public const val MAX_REPEATS: Int = KoreLimits.MAX_VALUES_PER_PARAMETER

    /**
     * The most levels of subcommands below the root command.
     *
     * @since 1.0.0
     */
    public const val MAX_COMMAND_DEPTH: Int = 8

    /**
     * The most arguments, options, flags and subcommands a single command may declare.
     *
     * @since 1.0.0
     */
    public const val MAX_DECLARATIONS: Int = 256

    /**
     * The most words an alias of a command stands for.
     *
     * @since 1.1.0
     */
    public const val MAX_ALIAS_WORDS: Int = 16

    /**
     * The most UTF-16 code units of an argument file.
     *
     * @since 1.1.0
     */
    public const val MAX_ARGUMENT_FILE_LENGTH: Int = 1_048_576

    /**
     * The most candidates klix gives a shell for one completion.
     *
     * @since 1.1.0
     */
    public const val MAX_SUGGESTIONS: Int = 1_000

    /**
     * The most columns of a table.
     *
     * @since 1.1.0
     */
    public const val MAX_TABLE_COLUMNS: Int = 32

    /**
     * The most rows of a table.
     *
     * @since 1.1.0
     */
    public const val MAX_TABLE_ROWS: Int = 10_000
}
