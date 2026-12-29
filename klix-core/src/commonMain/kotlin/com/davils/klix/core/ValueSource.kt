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

/**
 * Gives the options of a tool values from somewhere else than the command line and the environment, such as a
 * configuration file.
 *
 * A tool declares its sources with `source` on its root command. For an option that neither the command line nor its
 * environment variable gives, klix asks the sources in the order of their declaration; the first one that answers wins.
 * Arguments are never asked for. An answer is untrusted like the command line: it is bounded by [Limits], read by the
 * converter of the option and checked by its rules.
 *
 * @since 1.1.0
 */
public interface ValueSource {
    /**
     * The name of the source in an error, such as the path of the file. klix escapes it.
     *
     * @since 1.1.0
     */
    public val name: String

    /**
     * Returns the texts this source has for an option.
     *
     * klix calls it in the coroutine of [Cli.execute], one option after the other. An exception becomes a problem of
     * the command line that names the source and the option, never the message of the exception; the cancellation of
     * the caller passes through.
     *
     * @param key the option.
     * @return the texts, one for an option with one value and `true` or `false` for a flag; `null` or an empty list
     * when the source has none.
     * @since 1.1.0
     */
    public suspend fun read(key: ValueSourceKey): List<String>?
}
