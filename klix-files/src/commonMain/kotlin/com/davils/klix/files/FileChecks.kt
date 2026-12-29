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

import com.davils.katalog.files.DiskDirectory
import com.davils.katalog.files.DiskEntry
import com.davils.katalog.files.DiskFile
import com.davils.katalog.files.DiskLink
import com.davils.katalog.files.Entry
import com.davils.katalog.files.FileInfo
import com.davils.katalog.files.access
import com.davils.katalog.files.infoOrNull
import com.davils.klix.core.declaration.ValueBuilder
import kotlin.jvm.JvmName

private const val MISSING: String = "does not exist"

/**
 * Refuses a file or a directory that does not exist or is of the other kind, before the action runs:
 * `argument("config", type = Converters.file(disk)) { mustExist() }`. A symbolic link counts as what it leads to.
 *
 * It is an early, friendly error and no protection: another process can replace the entry between the check and its
 * use. Only what the action opens through `katalog-files` is what it reads.
 *
 * @param T the type of the entry.
 * @since 1.1.0
 */
public fun <T : Entry> ValueBuilder<T>.mustExist() {
    check(MISSING) { entry -> entry.infoOrNull() != null }
    check("is not of the right kind, a file or a directory") { entry -> isOfItsKind(entry, entry.infoOrNull()) }
}

/**
 * Refuses a path with nothing at it, before the action runs. It is an early, friendly error and no protection, as
 * `mustExist` of a file is.
 *
 * @since 1.1.0
 */
@JvmName("pathMustExist")
public fun ValueBuilder<DiskEntry>.mustExist() {
    check(MISSING) { entry -> entry.exists() }
}

/**
 * Refuses an input that is neither the standard input nor an existing file, before the action runs. It is an early,
 * friendly error and no protection, as `mustExist` of a file is.
 *
 * @since 1.1.0
 */
@JvmName("inputMustExist")
public fun ValueBuilder<InputFile>.mustExist() {
    check("is not an existing file") { input -> input.file == null || isFile(input.file) }
}

/**
 * Refuses a file the tool may not read or a directory it may not list, and one that does not exist, before the action
 * runs. It is an early, friendly error and no protection, as `mustExist` is.
 *
 * @param T the type of the entry.
 * @since 1.1.0
 */
public fun <T : Entry> ValueBuilder<T>.mustBeReadable() {
    check("cannot be read") { entry -> entry.infoOrNull() != null && entry.access().isReadable }
}

/**
 * Refuses a file the tool may not write or a directory whose entries it may not change, and one that does not exist,
 * before the action runs. It is an early, friendly error and no protection, as `mustExist` is.
 *
 * @param T the type of the entry.
 * @since 1.1.0
 */
public fun <T : Entry> ValueBuilder<T>.mustBeWritable() {
    check("cannot be written") { entry -> entry.infoOrNull() != null && entry.access().isWritable }
}

private fun isOfItsKind(entry: Entry, info: FileInfo?): Boolean {
    val isDirectoryExpected = entry is DiskDirectory
    return entry is DiskLink || info?.isDirectory == isDirectoryExpected
}

private suspend fun isFile(file: DiskFile): Boolean = isOfItsKind(file, file.infoOrNull())
