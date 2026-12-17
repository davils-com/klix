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

import com.davils.klix.core.Style
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val TEXT: String = "x"

class StylesTest : FunSpec({
    context("stylesAllowed") {
        test("allows styles in an environment without NO_COLOR and TERM") {
            stylesAllowed(emptyMap()) shouldBe true
        }

        test("refuses styles when NO_COLOR is set") {
            stylesAllowed(mapOf("NO_COLOR" to "1")) shouldBe false
        }

        test("allows styles when NO_COLOR is empty") {
            stylesAllowed(mapOf("NO_COLOR" to "")) shouldBe true
        }

        test("refuses styles on a dumb terminal") {
            stylesAllowed(mapOf("TERM" to "dumb")) shouldBe false
        }
    }

    context("painted") {
        test("wraps the text in the codes of its styles and a reset") {
            painted(TEXT, listOf(Style.BOLD, Style.GREEN), isEnabled = true) shouldBe "\u001B[1;32mx\u001B[0m"
        }

        test("leaves the text as it is when styles are off") {
            painted(TEXT, listOf(Style.RED), isEnabled = false) shouldBe TEXT
        }

        test("leaves the text as it is without styles") {
            painted(TEXT, emptyList(), isEnabled = true) shouldBe TEXT
        }
    }
})
