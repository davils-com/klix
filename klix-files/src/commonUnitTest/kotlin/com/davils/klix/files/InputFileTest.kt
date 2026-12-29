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

import com.davils.katalog.files.FileException
import com.davils.katalog.files.withTempDirectory
import com.davils.katalog.files.write
import com.davils.klix.files.fixture.disk
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.core.size.bytes
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.readLine
import kotlinx.io.writeString

private const val LIMIT: Int = 4
private const val TEXT: String = "äb\n"

private fun standardOf(text: String): Buffer {
    val buffer = Buffer()
    buffer.writeString(text)
    return buffer
}

class InputFileTest : FunSpec({
    val small = disk { limits { maxReadSize = LIMIT.bytes } }

    test("a dash reads the standard input") {
        val input = Converters.input(small) { standardOf(TEXT) }.convert("-")

        input.file shouldBe null
        input.toString() shouldBe "-"
        input.readText() shouldBe TEXT
        input.read { source -> source.readLine() } shouldBe "äb"
    }

    test("a path reads the file") {
        small.withTempDirectory { folder ->
            val file = folder.file("-")
            file.write(TEXT)
            val input = Converters.input(small) { error("not read") }.convert(file.path.toString())

            input.toString() shouldBe file.path.toString()
            input.readText() shouldBe TEXT
            input.read { source -> source.readLine() } shouldBe "äb"
        }
    }

    test("reads as much as the disk allows, and not one byte more") {
        val fitting = Converters.input(small) { standardOf("a".repeat(LIMIT)) }.convert("-")
        val tooLong = Converters.input(small) { standardOf("a".repeat(LIMIT + 1)) }.convert("-")

        fitting.readText() shouldBe "aaaa"
        shouldThrow<IOException> { tooLong.readBytes() }
        small.withTempDirectory { folder ->
            val file = folder.file("long.txt")
            file.write("a".repeat(LIMIT + 1))
            val input = Converters.input(small).convert(file.path.toString())
            shouldThrow<FileException> { input.readText() }
        }
    }

    test("refuses what is no text") {
        val broken = Buffer()
        broken.writeByte(-1)

        val input = Converters.input(small) { broken }.convert("-")

        shouldThrow<CharacterCodingException> { input.readText() }
    }
})
