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

import com.davils.katalog.files.readText
import com.davils.katalog.files.withTempDirectory
import com.davils.klix.files.fixture.disk
import com.davils.kore.core.arguments.conversion.Converters
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.Buffer
import kotlinx.io.readString
import kotlinx.io.writeString

private const val TEXT: String = "ä\n\u001B[1m"

class OutputFileTest : FunSpec({
    val disk = disk()

    test("a dash writes to the standard output, as it is") {
        val standard = Buffer()
        val output = Converters.output(disk) { standard }.convert("-")

        output.write(TEXT)
        output.write { sink -> sink.writeString("end") }

        output.file shouldBe null
        output.toString() shouldBe "-"
        standard.readString() shouldBe TEXT + "end"
    }

    test("a path writes the file, with its options") {
        disk.withTempDirectory { folder ->
            val file = folder.directory("new").file("a.txt")
            val output = Converters.output(disk) { error("not written") }.convert(file.path.toString())

            output.write(TEXT) { createParents() }

            output.toString() shouldBe file.path.toString()
            file.readText() shouldBe TEXT
        }
    }
})
