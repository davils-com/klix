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
@file:OptIn(ExperimentalForeignApi::class, UnsafeNumber::class)

package com.davils.klix.files.internal

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UnsafeNumber
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.RawSink
import kotlinx.io.readByteArray
import platform.posix.FILE
import platform.posix.fflush
import platform.posix.fwrite

private const val CHUNK_SIZE: Long = 8192L

internal class StreamSink(private val stream: CPointer<FILE>?) : RawSink {
    override fun write(source: Buffer, byteCount: Long) {
        var remaining = byteCount
        while (remaining > 0L) {
            val bytes = source.readByteArray(minOf(a = remaining, b = CHUNK_SIZE).toInt())
            writeChunk(bytes)
            remaining -= bytes.size
        }
    }

    override fun flush() {
        if (fflush(stream) != 0) throw failure()
    }

    override fun close() {
        flush()
    }

    private fun writeChunk(bytes: ByteArray) {
        val count = bytes.usePinned { pinned ->
            fwrite(pinned.addressOf(0), 1.convert(), bytes.size.convert(), stream).toInt()
        }
        if (count < bytes.size) throw failure()
    }

    private fun failure(): IOException = IOException("The standard output cannot be written")
}
