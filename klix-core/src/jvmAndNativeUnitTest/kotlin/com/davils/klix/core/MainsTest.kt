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

import com.davils.klix.core.fixture.Exited
import com.davils.klix.core.fixture.INIT
import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.klix.core.fixture.initializer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class MainsTest : FunSpec({
    context("runMain") {
        test("ends the process with the exit code after writing the version") {
            val terminal = RecordingTerminal()

            val exited = shouldThrow<Exited> {
                initializer().runMain(arrayOf("--version"), terminal) { code -> throw Exited(code) }
            }

            exited.code shouldBe 0
            terminal.stdout shouldBe "davils 1.0.0\n"
        }

        test("ends the process with the usage code for a wrong command line") {
            val terminal = RecordingTerminal()

            val exited = shouldThrow<Exited> {
                initializer().runMain(arrayOf(INIT), terminal) { code -> throw Exited(code) }
            }

            exited.code shouldBe CommandExitCodes.USAGE.value
        }

        test("writes no restoration when the command ends") {
            val terminal = RecordingTerminal(hasStyles = true)
            val program = cli("tool") { run { terminal.write("ok\n") } }

            val exited = shouldThrow<Exited> {
                program.runMain(emptyArray(), terminal) { code -> throw Exited(code) }
            }

            exited.code shouldBe 0
            terminal.stdout shouldBe "ok\n"
            terminal.stderr shouldBe ""
        }
    }
})
