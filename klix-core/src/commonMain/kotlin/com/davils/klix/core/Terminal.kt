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
 * The terminal a command line program reads from and writes to.
 *
 * A [Cli] writes its help and its results to [write] and its errors and warnings to [writeError]. Every text it writes
 * is escaped already, so an implementation writes it as given. An implementation must be safe to call from the
 * coroutine that executes the command.
 *
 * @since 1.0.0
 */
public interface Terminal {
    /**
     * Whether a person can answer on this terminal, which is `false` for a pipe, a file or a build server.
     *
     * @since 1.0.0
     */
    public val isInteractive: Boolean

    /**
     * Writes [text] to the standard output, as given.
     *
     * @param text the text, with its own line breaks.
     * @since 1.0.0
     */
    public fun write(text: String)

    /**
     * Writes [text] to the standard error, as given.
     *
     * @param text the text, with its own line breaks.
     * @since 1.0.0
     */
    public fun writeError(text: String)
}
