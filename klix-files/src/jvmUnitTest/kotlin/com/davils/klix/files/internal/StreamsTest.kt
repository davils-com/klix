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

import com.davils.klix.files.InputFile
import com.davils.klix.files.OutputFile
import com.davils.klix.files.fixture.disk
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.PrintStream

private const val LENGTH: Int = 100_000

class StreamsTest : FunSpec({
    val disk = disk()
    val bytes = ByteArray(LENGTH) { index -> index.toByte() }

    test("the standard input is read whole and stays open") {
        val stream = object : ByteArrayInputStream(bytes) {
            var isClosed: Boolean = false

            override fun close() {
                isClosed = true
            }
        }
        val input = InputFile(file = null, disk = disk, standard = { StreamSource(stream) })

        input.readBytes() shouldBe bytes
        input.readBytes() shouldBe ByteArray(0)
        stream.isClosed shouldBe false
    }

    test("the standard output takes the bytes as they are and stays open") {
        val written = ByteArrayOutputStream()
        val stream = PrintStream(written)
        val output = OutputFile(file = null, disk = disk, standard = { StreamSink(stream) })

        output.write { sink -> sink.write(bytes) }
        stream.print("end")
        stream.flush()

        written.toByteArray() shouldBe bytes + "end".encodeToByteArray()
    }

    test("a standard output that cannot be written is an error") {
        val broken = object : OutputStream() {
            override fun write(value: Int): Unit = throw IOException("Broken pipe")
        }
        val output = OutputFile(file = null, disk = disk, standard = { StreamSink(PrintStream(broken)) })

        shouldThrow<IOException> { output.write("text") }
    }

    test("the streams of the process are what a dash stands for") {
        standardInput().close()
        standardOutput().close()

        System.out.checkError() shouldBe false
    }
})
