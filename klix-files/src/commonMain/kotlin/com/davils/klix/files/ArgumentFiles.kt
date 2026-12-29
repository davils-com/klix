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
import com.davils.klix.core.declaration.CommandBuilder
import com.davils.klix.files.internal.DiskArgumentFiles

/**
 * Lets the user keep arguments in files of [disk]: `tool @release.args` reads the arguments from the file
 * `release.args`. Only the root command declares it.
 *
 * The files are UTF-8 text, read as `argumentFiles` with a reader of its own describes. Whoever may choose the
 * arguments chooses the file too, and an error can quote a word of it. A tool that runs with more rights than its
 * caller must not declare it, because it would show the caller files the caller cannot read. A pipe works as well, such
 * as `@<(command)` of a shell; one that nobody writes to keeps the tool waiting.
 *
 * @param disk the disk the paths belong to.
 * @since 1.1.0
 */
public fun CommandBuilder.argumentFiles(disk: Disk) {
    argumentFiles(DiskArgumentFiles(disk))
}
