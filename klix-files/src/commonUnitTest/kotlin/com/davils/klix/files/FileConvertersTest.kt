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

import com.davils.katalog.files.FileLimits
import com.davils.klix.files.fixture.disk
import com.davils.klix.files.fixture.problemOf
import com.davils.klix.files.fixture.ran
import com.davils.kore.core.arguments.conversion.ConversionException
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private const val NOTES: String = "notes.txt"

class FileConvertersTest : FunSpec({
    val disk = disk()

    test("a path, a file and a directory are values of the disk") {
        val shown = ran(NOTES, "a.txt", "out") {
            val path by argument("path", type = Converters.path(disk))
            val file by argument("file", type = Converters.file(disk))
            val directory by argument("directory", type = Converters.directory(disk))
            run { terminal.write("${path.path} ${file.path} ${directory.path}") }
        }

        shown.stdout shouldBe "notes.txt a.txt out"
    }

    test("an empty path is refused") {
        problemOf("") {
            argument("path", type = Converters.path(disk))
            run {}
        } shouldBe """error: invalid value for "<path>": "" is an empty path"""
    }

    test("a text that is no path is refused with its reason") {
        listOf(Converters.path(disk), Converters.file(disk), Converters.directory(disk)).forEach { converter ->
            shouldThrow<ConversionException> { converter.convert("a\u0000b") }.message shouldContain "holds a character"
        }
        val long = "a/".repeat(FileLimits.MAX_PATH_LENGTH)
        shouldThrow<ConversionException> { Converters.path(disk).convert(long) }.message shouldContain "too long"
    }

    test("a hostile path is safe to show") {
        HostileFragments.all.forEach { fragment ->
            val problem = problemOf("missing$fragment") {
                argument("path", type = Converters.file(disk)) { mustExist() }
                run {}
            }

            isSafeToShow(problem) shouldBe true
        }
    }

    test("the help names the types") {
        val shown = ran("--help") {
            optional("--path", type = Converters.path(disk))
            optional("--config", type = Converters.input(disk))
            optional("--output", type = Converters.directory(disk))
            run {}
        }.stdout

        shown shouldContain "--path <path>"
        shown shouldContain "--config <file>"
        shown shouldContain "--output <directory>"
    }
})
