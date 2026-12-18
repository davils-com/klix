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
package com.davils.klix.testing

/**
 * The text a terminal in raw mode sends for the keys that drive the prompts of klix, to put into the script of a
 * [ScriptedTerminal].
 *
 * Each is the sequence of a POSIX terminal, so a script runs through the same decoding as typed keys. Text to type is
 * written into a script as it is, such as `"demo"`.
 *
 * @since 1.1.0
 */
public object Keys {
    /**
     * The Enter key, which answers a prompt.
     *
     * @since 1.1.0
     */
    public const val ENTER: String = "\r"

    /**
     * The Backspace key, which removes the last character typed.
     *
     * @since 1.1.0
     */
    public const val BACKSPACE: String = "\u007F"

    /**
     * The arrow key Up, which moves the cursor of a selection to the choice above.
     *
     * @since 1.1.0
     */
    public const val UP: String = "\u001B[A"

    /**
     * The arrow key Down, which moves the cursor of a selection to the choice below.
     *
     * @since 1.1.0
     */
    public const val DOWN: String = "\u001B[B"

    /**
     * The Space key, which marks or unmarks a choice of a selection of several choices.
     *
     * @since 1.1.0
     */
    public const val SPACE: String = " "

    /**
     * Ctrl+C, which cancels a prompt and ends the command with exit code 130.
     *
     * @since 1.1.0
     */
    public const val CTRL_C: String = "\u0003"

    /**
     * Ctrl+D, the end of the input, which cancels a prompt and ends the command with exit code 130.
     *
     * @since 1.1.0
     */
    public const val CTRL_D: String = "\u0004"
}
