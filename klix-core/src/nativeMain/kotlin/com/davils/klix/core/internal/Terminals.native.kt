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
@file:OptIn(ExperimentalForeignApi::class, ExperimentalAtomicApi::class)

package com.davils.klix.core.internal

import com.davils.kore.core.processEnvironment
import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.fileno
import platform.posix.isatty
import platform.posix.stdin
import platform.posix.stdout
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.time.Duration

private const val END_OF_INPUT: String = "\u0004"

internal actual fun standardDevice(): TerminalDevice = object : TerminalDevice {
    override val isInteractive: Boolean = isatty(fileno(stdin)) != 0 && isatty(fileno(stdout)) != 0

    private val environment: Map<String, String> = processEnvironment()

    override val hasCursorControl: Boolean = cursorControlAllowed(environment) && enableStyles()

    override val hasStyles: Boolean = hasCursorControl && stylesAllowed(environment)

    override val hasInput: Boolean = isInteractive

    private val savedMode: AtomicReference<ByteArray?> = AtomicReference(null)

    private val decoder: Utf8Decoder = Utf8Decoder()

    override fun write(text: String) {
        writeStandardOutput(text)
    }

    override fun writeError(text: String) {
        writeStandardError(text)
    }

    override fun enterRawMode(): Boolean {
        val saved = enterStandardRawMode() ?: return false
        savedMode.update { current -> current ?: saved }
        return true
    }

    override fun leaveRawMode() {
        savedMode.exchange(null)?.let(::leaveStandardRawMode)
    }

    override fun read(timeout: Duration): String? {
        val bytes = readStandardInput(timeout) ?: return null
        return bytes.takeIf { it.isNotEmpty() }?.let(decoder::decoded) ?: END_OF_INPUT
    }

    override fun windowSize(): WindowSize? = standardWindowSize()
}
