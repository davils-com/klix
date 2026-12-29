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
package com.davils.klix.files

import com.davils.katalog.files.Disk
import com.davils.katalog.files.DiskFile
import com.davils.katalog.files.read
import com.davils.katalog.files.readBytes
import com.davils.klix.files.internal.boundedBytes
import com.davils.klix.files.internal.nameOf
import kotlinx.coroutines.withContext
import kotlinx.io.RawSource
import kotlinx.io.Source
import kotlinx.io.buffered

/**
 * What a command reads: a file of the disk, or the standard input when the user gave `-`.
 *
 * `Converters.input(disk)` creates it. The standard input can be read once.
 *
 * @property file the file, or `null` for the standard input.
 * @since 1.1.0
 */
public class InputFile internal constructor(
    public val file: DiskFile?,
    private val disk: Disk,
    private val standard: () -> RawSource,
) {
    /**
     * Reads through a buffered source that [block] receives, for content of any length: `read { it.readLine() }`.
     *
     * The source must not escape [block], which runs in the context of the disk and may block it. The source is
     * closed afterwards, the standard input of the process stays open.
     *
     * @param T the type of the result.
     * @param block reads from the source.
     * @return what [block] returns.
     * @throws com.davils.katalog.files.FileException if the file is missing or a read of it fails.
     * @throws kotlinx.io.IOException if a read of the standard input fails.
     * @since 1.1.0
     */
    public suspend fun <T> read(block: (Source) -> T): T {
        val found = file ?: return withContext(disk.configuration.context) {
            val opened = standard()
            opened.buffered().use(block)
        }
        return found.read(block)
    }

    /**
     * Reads everything as bytes, at most as many as the limit `maxReadSize` of the disk allows.
     *
     * @return the content.
     * @throws com.davils.katalog.files.FileException if the file is missing, longer than the limit or cannot be read.
     * @throws kotlinx.io.IOException if the standard input is longer than the limit or cannot be read.
     * @since 1.1.0
     */
    public suspend fun readBytes(): ByteArray {
        val limit = disk.configuration.limits.maxReadSize
        val found = file ?: return read { source -> boundedBytes(source, limit) }
        return found.readBytes()
    }

    /**
     * Reads everything as UTF-8 text, at most as many bytes as the limit `maxReadSize` of the disk allows.
     *
     * @return the text.
     * @throws CharacterCodingException if the content is no valid UTF-8.
     * @throws com.davils.katalog.files.FileException if the file is missing, longer than the limit or cannot be read.
     * @throws kotlinx.io.IOException if the standard input is longer than the limit or cannot be read.
     * @since 1.1.0
     */
    public suspend fun readText(): String = readBytes().decodeToString(throwOnInvalidSequence = true)

    /**
     * Returns what the user gave: the path of the file, or `-`. The text is not escaped.
     *
     * @return the path or `-`.
     * @since 1.1.0
     */
    override fun toString(): String = nameOf(file)
}
