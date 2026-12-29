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

import com.davils.katalog.files.Disk
import com.davils.katalog.files.read
import com.davils.klix.core.ArgumentFileReader
import kotlinx.io.Source
import kotlinx.io.readByteArray

private const val MOST_BYTES_PER_CHARACTER: Long = 3L

internal class DiskArgumentFiles(private val disk: Disk) : ArgumentFileReader {
    override suspend fun read(path: String, limit: Int): String {
        val file = disk.file(pathOf(path, disk.style))
        val most = limit * MOST_BYTES_PER_CHARACTER
        return file.read { source -> textOf(source, most) }
    }

    private fun textOf(source: Source, most: Long): String {
        if (!source.request(most + 1L)) return source.readByteArray().decodeToString(throwOnInvalidSequence = true)
        val beginning = source.readByteArray((most + 1L).toInt())
        return beginning.decodeToString()
    }
}
