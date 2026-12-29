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
import com.davils.katalog.files.WriteOptions
import com.davils.katalog.files.write
import com.davils.klix.files.internal.nameOf
import kotlinx.coroutines.withContext
import kotlinx.io.RawSink
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.writeString

/**
 * What a command writes: a file of the disk, or the standard output when the user gave `-`.
 *
 * `Converters.output(disk)` creates it. A file is written atomically and durably, as `katalog-files` does: a failure
 * leaves the old content. What was already written to the standard output cannot be taken back.
 *
 * @property file the file, or `null` for the standard output.
 * @since 1.1.0
 */
public class OutputFile internal constructor(
    public val file: DiskFile?,
    private val disk: Disk,
    private val standard: () -> RawSink,
) {
    /**
     * Writes through a buffered sink that [content] fills, for content of any length.
     *
     * The sink must not escape [content], which runs in the context of the disk and may block it. The standard output
     * is flushed afterwards and stays open. It takes the bytes as they are, on Windows without turning line feeds
     * into `\r\n`. Bytes such as escape sequences reach the terminal unchanged, so escape untrusted text first.
     *
     * @param options declares how a file is written, such as `createParents()`; they do not apply to the standard
     * output.
     * @param content writes to the sink.
     * @throws com.davils.katalog.files.FileException if the file cannot be written.
     * @throws kotlinx.io.IOException if a write to the standard output fails, such as to a closed pipe.
     * @since 1.1.0
     */
    public suspend fun write(options: WriteOptions.() -> Unit = {}, content: (Sink) -> Unit) {
        val found = file ?: return withContext(disk.configuration.context) {
            val opened = standard()
            opened.buffered().use(content)
        }
        found.write(options, content)
    }

    /**
     * Writes [text] as UTF-8, as `write` with a sink does.
     *
     * @param text the text.
     * @param options declares how a file is written, such as `createParents()`; they do not apply to the standard
     * output.
     * @throws com.davils.katalog.files.FileException if the file cannot be written.
     * @throws kotlinx.io.IOException if a write to the standard output fails, such as to a closed pipe.
     * @since 1.1.0
     */
    public suspend fun write(text: String, options: WriteOptions.() -> Unit = {}) {
        write(options) { sink -> sink.writeString(text) }
    }

    /**
     * Returns what the user gave: the path of the file, or `-`. The text is not escaped.
     *
     * @return the path or `-`.
     * @since 1.1.0
     */
    override fun toString(): String = nameOf(file)
}
