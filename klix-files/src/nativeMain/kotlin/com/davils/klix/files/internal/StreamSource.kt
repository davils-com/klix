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
import kotlinx.io.RawSource
import platform.posix.FILE
import platform.posix.ferror
import platform.posix.fread

private const val CHUNK_SIZE: Int = 8192
private const val END: Long = -1L

internal class StreamSource(private val stream: CPointer<FILE>?) : RawSource {
    override fun readAtMostTo(sink: Buffer, byteCount: Long): Long {
        if (byteCount == 0L) return 0L
        val bytes = ByteArray(minOf(a = byteCount, b = CHUNK_SIZE.toLong()).toInt())
        val count = bytes.usePinned { pinned ->
            fread(pinned.addressOf(0), 1.convert(), bytes.size.convert(), stream).toInt()
        }
        if (count == 0 && ferror(stream) != 0) throw IOException("The standard input cannot be read")
        sink.write(bytes, startIndex = 0, endIndex = count)
        return count.toLong().takeIf { it > 0L } ?: END
    }

    override fun close() = Unit
}
