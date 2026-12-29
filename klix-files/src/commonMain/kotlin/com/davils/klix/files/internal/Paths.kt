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

import com.davils.katalog.files.DiskFile
import com.davils.katalog.files.FilePath
import com.davils.katalog.files.FilePathProblem
import com.davils.katalog.files.PathStyle
import com.davils.kore.core.arguments.conversion.ConversionException

internal const val STANDARD_NAME: String = "-"

internal fun nameOf(file: DiskFile?): String {
    if (file == null) return STANDARD_NAME
    return file.path.toString()
}

internal fun pathOf(raw: String, style: PathStyle): FilePath {
    if (raw.isEmpty()) throw ConversionException("is an empty path")
    val problem = FilePath.problemOf(raw, style)
    if (problem != null) throw ConversionException(reasonOf(problem))
    return FilePath.parse(raw, style)
}

internal fun reasonOf(problem: FilePathProblem): String = when (problem) {
    FilePathProblem.TooLong -> "is too long for a path"
    FilePathProblem.InvalidRoot -> "starts with an incomplete drive or share"
    FilePathProblem.DeviceNamespace -> "names a device"
    FilePathProblem.EmptyName -> "has an empty name"
    FilePathProblem.InvalidCharacter -> "holds a character that no path may hold"
    FilePathProblem.ReservedName -> "holds a name that Windows reserves for a device"
    FilePathProblem.TrailingDotOrSpace -> "holds a name that ends with a dot or a space"
    FilePathProblem.NameTooLong -> "holds a name that is too long"
    FilePathProblem.InvalidUri -> "is no URI of a file"
}
