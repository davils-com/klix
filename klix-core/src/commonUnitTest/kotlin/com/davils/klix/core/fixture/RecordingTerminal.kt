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

import com.davils.klix.core.Terminal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val DEFAULT_COLUMNS: Int = 80
private const val DEFAULT_ROWS: Int = 24

internal class RecordingTerminal(
    override val isInteractive: Boolean = false,
    override val hasStyles: Boolean = false,
    override val hasCursorControl: Boolean = hasStyles,
    override val hasInput: Boolean = false,
    private val input: List<String> = emptyList(),
    override val columns: Int = DEFAULT_COLUMNS,
    override val rows: Int = DEFAULT_ROWS,
    private val onWriteError: (String) -> Unit = {},
) : Terminal {
    private val output: StringBuilder = StringBuilder()
    private val errors: StringBuilder = StringBuilder()
    private var inputReadings: Int = 0
    private var consumed: Int = 0

    val stdout: String get() = output.toString()
    val stderr: String get() = errors.toString()
    val readings: Int get() = inputReadings

    override fun write(text: String) {
        output.append(text)
    }

    override suspend fun <T> readingInput(block: suspend (input: Flow<String>) -> T): T {
        inputReadings += 1
        return block(remainingInput())
    }

    override fun writeError(text: String) {
        errors.append(text)
        onWriteError(text)
    }

    private fun remainingInput(): Flow<String> = flow {
        while (consumed < input.size) {
            val chunk = input[consumed]
            consumed += 1
            emit(chunk)
        }
    }
}
