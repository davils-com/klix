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

import com.davils.katalog.files.FilePath
import com.davils.katalog.files.PathStyle
import com.davils.katalog.files.create
import com.davils.katalog.files.withTempDirectory
import com.davils.katalog.files.write
import com.davils.klix.core.declaration.CommandBuilder
import com.davils.klix.files.fixture.disk
import com.davils.klix.files.fixture.problemOf
import com.davils.kore.core.arguments.conversion.Converters
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith

private const val PATH: String = "path"
private const val MISSING: String = "does not exist"
private const val WRONG_KIND: String = "is not of the right kind, a file or a directory"

class FileChecksTest : FunSpec({
    val disk = disk()
    val file: CommandBuilder.() -> Unit = {
        argument(PATH, type = Converters.file(disk)) { mustExist() }
        run {}
    }
    val directory: CommandBuilder.() -> Unit = {
        argument(PATH, type = Converters.directory(disk)) { mustExist() }
        run {}
    }
    val either: CommandBuilder.() -> Unit = {
        argument(PATH, type = Converters.path(disk)) { mustExist() }
        run {}
    }
    val input: CommandBuilder.() -> Unit = {
        argument(PATH, type = Converters.input(disk)) { mustExist() }
        run {}
    }
    val usable: CommandBuilder.() -> Unit = {
        argument(PATH, type = Converters.file(disk)) {
            mustBeReadable()
            mustBeWritable()
        }
        run {}
    }

    test("an existing entry of the right kind passes") {
        disk.withTempDirectory { folder ->
            val notes = folder.file("notes.txt")
            notes.write("x")
            val name = notes.path.toString()

            listOf(file, either, input, usable).forEach { declaration ->
                problemOf(name, declaration = declaration) shouldBe ""
            }
            problemOf(folder.path.toString(), declaration = directory) shouldBe ""
            problemOf(folder.path.toString(), declaration = either) shouldBe ""
        }
    }

    test("a missing entry is refused") {
        disk.withTempDirectory { folder ->
            val name = folder.file("missing").path.toString()

            listOf(file, directory, either).forEach { declaration ->
                problemOf(name, declaration = declaration) shouldEndWith MISSING
            }
            problemOf(name, declaration = input) shouldEndWith "is not an existing file"
            problemOf(name, declaration = usable) shouldEndWith "cannot be read"
            problemOf(name) {
                argument(PATH, type = Converters.directory(disk)) { mustBeWritable() }
                run {}
            } shouldEndWith "cannot be written"
        }
    }

    test("an entry of the other kind is refused") {
        disk.withTempDirectory { folder ->
            val notes = folder.file("notes.txt")
            notes.write("x")

            problemOf(folder.path.toString(), declaration = file) shouldEndWith WRONG_KIND
            problemOf(notes.path.toString(), declaration = directory) shouldEndWith WRONG_KIND
            problemOf(folder.path.toString(), declaration = input) shouldEndWith "is not an existing file"
        }
    }

    test("a symbolic link counts as what it leads to").config(enabled = disk.style == PathStyle.Posix) {
        disk.withTempDirectory { folder ->
            val inner = folder.directory("inner")
            inner.create()
            val link = folder.link("link")
            link.create(target = inner.path)
            val broken = folder.link("broken")
            broken.create(target = folder.file("missing").path)

            problemOf(link.path.toString(), declaration = directory) shouldBe ""
            problemOf(link.path.toString(), declaration = file) shouldEndWith WRONG_KIND
            problemOf(broken.path.toString(), declaration = file) shouldEndWith MISSING
            problemOf(link.path.toString()) {
                val links = Converters.custom(typeName = "link") { raw -> disk.link(FilePath.parse(raw, disk.style)) }
                argument(PATH, type = links) { mustExist() }
                run {}
            } shouldBe ""
        }
    }

    test("the standard input needs no file") {
        problemOf("-", declaration = input) shouldBe ""
    }
})
