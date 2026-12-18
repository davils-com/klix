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
package com.davils.klix.core.fixture

import com.davils.klix.core.internal.TerminalDevice
import com.davils.klix.core.internal.WindowSize
import kotlin.time.Duration

private const val END_OF_INPUT: String = "\u0004"

internal class FakeDevice(
    chunks: List<String?> = emptyList(),
    private val isRawModeSupported: Boolean = true,
    private val isInputEnding: Boolean = true,
    private val size: WindowSize? = null,
    override val isInteractive: Boolean = true,
    override val hasInput: Boolean = isInteractive,
    override val hasCursorControl: Boolean = true,
    override val hasStyles: Boolean = hasCursorControl,
) : TerminalDevice {
    private val pending: ArrayDeque<String?> = ArrayDeque(chunks)
    private val recordedCalls: MutableList<String> = mutableListOf()
    private val output: StringBuilder = StringBuilder()
    private val errors: StringBuilder = StringBuilder()

    val calls: List<String> get() = recordedCalls
    val stdout: String get() = output.toString()
    val stderr: String get() = errors.toString()

    override fun write(text: String) {
        output.append(text)
    }

    override fun writeError(text: String) {
        errors.append(text)
    }

    override fun enterRawMode(): Boolean {
        recordedCalls.add("enterRawMode")
        return isRawModeSupported
    }

    override fun leaveRawMode() {
        recordedCalls.add("leaveRawMode")
    }

    override fun read(timeout: Duration): String? {
        if (pending.isEmpty()) return END_OF_INPUT.takeIf { isInputEnding }
        return pending.removeFirst()
    }

    override fun windowSize(): WindowSize? = size
}
