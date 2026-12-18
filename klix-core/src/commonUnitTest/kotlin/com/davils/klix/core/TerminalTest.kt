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
package com.davils.klix.core

import com.davils.klix.core.fixture.RecordingTerminal
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val DEFAULT_COLUMNS: Int = 80
private const val DEFAULT_ROWS: Int = 24

class TerminalTest : FunSpec({
    context("writeln") {
        test("writes the text and a line break to the standard output") {
            val terminal = RecordingTerminal()

            terminal.writeln("hello")

            terminal.stdout shouldBe "hello\n"
            terminal.stderr shouldBe ""
        }

        test("writes an empty line without text") {
            val terminal = RecordingTerminal()

            terminal.writeln()

            terminal.stdout shouldBe "\n"
        }
    }

    context("a terminal of version 1.0.0") {
        val legacy = object : Terminal {
            override val isInteractive: Boolean = false

            override fun write(text: String) = Unit

            override fun writeError(text: String) = Unit
        }

        test("reads no input") {
            shouldThrow<IllegalStateException> { legacy.readingInput { } }
        }

        test("reports no input, even when it is interactive and shows styles") {
            val styled = object : Terminal {
                override val isInteractive: Boolean = true

                override val hasStyles: Boolean = true

                override fun write(text: String) = Unit

                override fun writeError(text: String) = Unit
            }

            listOf(legacy.hasInput, styled.hasInput) shouldBe listOf(false, false)
        }

        test("is 80 columns wide and 24 rows high") {
            legacy.columns shouldBe DEFAULT_COLUMNS
            legacy.rows shouldBe DEFAULT_ROWS
        }
    }

    context("the standard terminal") {
        test("is not interactive while tests run without a terminal") {
            Terminal.standard().isInteractive shouldBe false
        }

        test("shows no styles while tests run without a terminal") {
            Terminal.standard().hasStyles shouldBe false
        }

        test("writes to the standard output and the standard error") {
            val terminal = Terminal.standard()

            shouldNotThrowAny {
                terminal.write("")
                terminal.writeError("")
            }
        }
    }
})
