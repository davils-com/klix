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
package com.davils.klix.files.internal

import kotlinx.io.Buffer
import kotlinx.io.RawSink
import kotlinx.io.readByteArray
import java.io.IOException
import java.io.PrintStream

private const val CHUNK_SIZE: Long = 8192L

internal class StreamSink(private val stream: PrintStream) : RawSink {
    override fun write(source: Buffer, byteCount: Long) {
        var remaining = byteCount
        while (remaining > 0L) {
            val bytes = source.readByteArray(minOf(a = remaining, b = CHUNK_SIZE).toInt())
            stream.write(bytes, 0, bytes.size)
            flush()
            remaining -= bytes.size
        }
    }

    override fun flush() {
        if (stream.checkError()) throw IOException("The standard output cannot be written")
    }

    override fun close() {
        flush()
    }
}
