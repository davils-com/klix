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
import com.davils.katalog.files.DiskDirectory
import com.davils.katalog.files.DiskEntry
import com.davils.katalog.files.DiskFile
import com.davils.klix.files.internal.STANDARD_NAME
import com.davils.klix.files.internal.pathOf
import com.davils.klix.files.internal.standardInput
import com.davils.klix.files.internal.standardOutput
import com.davils.kore.core.arguments.conversion.Converter
import com.davils.kore.core.arguments.conversion.Converters
import kotlinx.io.RawSink
import kotlinx.io.RawSource

/**
 * Converts text to an entry of [disk] of any kind: `argument("path", type = Converters.path(disk))`.
 *
 * Converting never touches the disk, so the entry may be missing; `mustExist()` checks that. A relative path starts at
 * the working directory. An empty text is refused, because it would mean the working directory, and so is a text
 * that is no path of the operating system.
 *
 * @param disk the disk the path belongs to.
 * @return the converter.
 * @since 1.1.0
 */
public fun Converters.path(disk: Disk): Converter<DiskEntry> =
    custom(typeName = "path") { raw -> disk.entry(pathOf(raw, disk.style)) }

/**
 * Converts text to a file of [disk]: `argument("config", type = Converters.file(disk))`.
 *
 * It reads a path as [path] does and never touches the disk; `mustExist()` checks that the file is there.
 *
 * @param disk the disk the path belongs to.
 * @return the converter.
 * @since 1.1.0
 */
public fun Converters.file(disk: Disk): Converter<DiskFile> =
    custom(typeName = "file") { raw -> disk.file(pathOf(raw, disk.style)) }

/**
 * Converts text to a directory of [disk]: `optional("--output", type = Converters.directory(disk))`.
 *
 * It reads a path as [path] does and never touches the disk; `mustExist()` checks that the directory is there.
 *
 * @param disk the disk the path belongs to.
 * @return the converter.
 * @since 1.1.0
 */
public fun Converters.directory(disk: Disk): Converter<DiskDirectory> =
    custom(typeName = "directory") { raw -> disk.directory(pathOf(raw, disk.style)) }

/**
 * Converts text to something a command reads: `-` is the standard input, everything else a file of [disk]. A file
 * named `-` is given as `./-`.
 *
 * @param disk the disk a path belongs to.
 * @param standard opens the standard input; a test passes a source of its own, such as a `Buffer`. The source is
 * closed after every read; the one of klix leaves the standard input of the process open.
 * @return the converter.
 * @since 1.1.0
 */
public fun Converters.input(disk: Disk, standard: () -> RawSource = ::standardInput): Converter<InputFile> =
    custom(typeName = "file") { raw ->
        val file = raw.takeUnless { it == STANDARD_NAME }?.let { path -> disk.file(pathOf(path, disk.style)) }
        InputFile(file = file, disk = disk, standard = standard)
    }

/**
 * Converts text to something a command writes: `-` is the standard output, everything else a file of [disk]. A file
 * named `-` is given as `./-`.
 *
 * @param disk the disk a path belongs to.
 * @param standard opens the standard output; a test passes a sink of its own, such as a `Buffer`. The sink is
 * closed after every write; the one of klix leaves the standard output of the process open.
 * @return the converter.
 * @since 1.1.0
 */
public fun Converters.output(disk: Disk, standard: () -> RawSink = ::standardOutput): Converter<OutputFile> =
    custom(typeName = "file") { raw ->
        val file = raw.takeUnless { it == STANDARD_NAME }?.let { path -> disk.file(pathOf(path, disk.style)) }
        OutputFile(file = file, disk = disk, standard = standard)
    }
