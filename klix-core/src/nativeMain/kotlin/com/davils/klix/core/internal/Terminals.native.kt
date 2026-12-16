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
@file:OptIn(ExperimentalForeignApi::class)

package com.davils.klix.core.internal

import com.davils.klix.core.Terminal
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.FILE
import platform.posix.fflush
import platform.posix.fileno
import platform.posix.fwrite
import platform.posix.isatty
import platform.posix.stderr
import platform.posix.stdin
import platform.posix.stdout

internal actual fun standardTerminal(): Terminal = object : Terminal {
    override val isInteractive: Boolean = isatty(fileno(stdin)) != 0 && isatty(fileno(stdout)) != 0

    override fun write(text: String) {
        writeTo(stream = stdout, text = text)
    }

    override fun writeError(text: String) {
        writeTo(stream = stderr, text = text)
    }
}

private fun writeTo(stream: CPointer<FILE>?, text: String) {
    val bytes = text.encodeToByteArray()
    if (bytes.isNotEmpty()) {
        bytes.usePinned { pinned -> fwrite(pinned.addressOf(0), 1.convert(), bytes.size.convert(), stream) }
    }
    fflush(stream)
}
