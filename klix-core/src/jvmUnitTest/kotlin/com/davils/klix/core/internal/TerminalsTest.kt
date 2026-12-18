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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val LINUX: String = "Linux"

class TerminalsTest : FunSpec({
    context("hasCursorControl") {
        test("keeps cursor control under NO_COLOR") {
            val environment = mapOf("NO_COLOR" to "1")

            hasCursorControl(isInteractive = true, osName = LINUX, environment = environment) shouldBe true
        }

        test("shows no cursor control on a dumb terminal") {
            val environment = mapOf("TERM" to "dumb")

            hasCursorControl(isInteractive = true, osName = LINUX, environment = environment) shouldBe false
        }
    }

    context("hasStyles") {
        test("shows styles on an interactive terminal outside Windows") {
            hasStyles(isInteractive = true, osName = LINUX, environment = emptyMap()) shouldBe true
        }

        test("shows no styles on Windows, which needs FFM for them") {
            hasStyles(isInteractive = true, osName = "Windows 11", environment = emptyMap()) shouldBe false
        }

        test("shows no styles without a terminal") {
            hasStyles(isInteractive = false, osName = LINUX, environment = emptyMap()) shouldBe false
        }

        test("shows no styles when NO_COLOR is set") {
            hasStyles(isInteractive = true, osName = LINUX, environment = mapOf("NO_COLOR" to "1")) shouldBe false
        }

        test("shows styles when the name of the system is unknown") {
            hasStyles(isInteractive = true, osName = null, environment = emptyMap()) shouldBe true
        }
    }
})
