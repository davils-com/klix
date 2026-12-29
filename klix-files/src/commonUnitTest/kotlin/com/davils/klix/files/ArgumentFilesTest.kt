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
import com.davils.katalog.files.withTempDirectory
import com.davils.katalog.files.write
import com.davils.klix.core.Limits
import com.davils.klix.core.declaration.CommandBuilder
import com.davils.klix.files.fixture.disk
import com.davils.klix.files.fixture.problemOf
import com.davils.klix.files.fixture.ran
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith

private const val NAME: String = "release.args"
private const val TOO_LONG: String = "is longer than ${Limits.MAX_ARGUMENT_FILE_LENGTH} characters"
private const val UNREADABLE: String = "could not be read"

class ArgumentFilesTest : FunSpec({
    val disk = disk()
    val reading: CommandBuilder.() -> Unit = {
        argumentFiles(disk)
        val words by arguments("word", count = 0..Limits.MAX_REPEATS)
        run { terminal.write(words.toString()) }
    }

    suspend fun DiskDirectory.argumentsOf(text: String): String {
        val file = file(NAME)
        file.write(text)
        return "@${file.path}"
    }

    test("give their arguments") {
        disk.withTempDirectory { folder ->
            ran(folder.argumentsOf("ä 'b c' # rest"), "d", declaration = reading).stdout shouldBe "[ä, b c, d]"
        }
    }

    test("are read up to their limit, and not one character more") {
        disk.withTempDirectory { folder ->
            val most = "€" + " ".repeat(Limits.MAX_ARGUMENT_FILE_LENGTH - 1)

            ran(folder.argumentsOf(most), declaration = reading).stdout shouldBe "[€]"
            problemOf(folder.argumentsOf("$most "), declaration = reading) shouldEndWith TOO_LONG
            problemOf(folder.argumentsOf("€".repeat(most.length + 1)), declaration = reading) shouldEndWith TOO_LONG
        }
    }

    test("are refused when they are missing or no text") {
        disk.withTempDirectory { folder ->
            val file = folder.file(NAME)
            val word = "@${file.path}"

            problemOf(word, declaration = reading) shouldEndWith UNREADABLE
            file.write(byteArrayOf(-1))
            problemOf(word, declaration = reading) shouldEndWith UNREADABLE
        }
    }
})
