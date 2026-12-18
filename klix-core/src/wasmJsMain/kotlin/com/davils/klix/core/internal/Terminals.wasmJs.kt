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
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.davils.klix.core.internal

import kotlin.time.Duration

private const val END_OF_INPUT: String = "\u0004"

internal actual fun standardDevice(): TerminalDevice = object : TerminalDevice {
    override val isInteractive: Boolean = false

    override val hasCursorControl: Boolean = false

    override val hasStyles: Boolean = false

    override val hasInput: Boolean = false

    override fun write(text: String) {
        writeOutput(text)
    }

    override fun writeError(text: String) {
        writeErrorOutput(text)
    }

    override fun enterRawMode(): Boolean = false

    override fun leaveRawMode() = Unit

    override fun read(timeout: Duration): String = END_OF_INPUT

    override fun windowSize(): WindowSize? = null
}

@JsFun(
    """(text) => (typeof process === "object" && process !== null && process.stdout)
        ? process.stdout.write(text) : console.log(text)""",
)
private external fun writeOutput(text: String)

@JsFun(
    """(text) => (typeof process === "object" && process !== null && process.stderr)
        ? process.stderr.write(text) : console.error(text)""",
)
private external fun writeErrorOutput(text: String)
