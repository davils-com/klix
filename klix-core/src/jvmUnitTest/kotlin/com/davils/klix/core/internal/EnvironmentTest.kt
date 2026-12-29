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
package com.davils.klix.core.internal

import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.klix.core.fixture.executed
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.TreeMap

class EnvironmentTest : FunSpec({
    test("a map that refuses null keys is an environment") {
        val environment = TreeMap(mapOf("HOME" to "/root"))

        val execution = executed(RecordingTerminal(), environment = environment) {
            optional("--name")
            run {}
        }

        execution.exitCode shouldBe CommandExitCodes.SUCCESS
    }
})
