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

class ConsoleKeysTest : FunSpec({
    context("consoleKeyText") {
        test("gives the character of a key press") {
            consoleKeyText(isKeyDown = true, repeatCount = 1, virtualKey = 0x41, character = 'a') shouldBe "a"
        }

        test("repeats the character as often as the record says") {
            consoleKeyText(isKeyDown = true, repeatCount = 3, virtualKey = 0x41, character = 'a') shouldBe "aaa"
        }

        test("gives nothing for a key release") {
            consoleKeyText(isKeyDown = false, repeatCount = 1, virtualKey = 0x41, character = 'a') shouldBe ""
        }

        test("gives nothing for a zero repeat count") {
            consoleKeyText(isKeyDown = true, repeatCount = 0, virtualKey = 0x41, character = 'a') shouldBe ""
        }

        test("translates the up arrow") {
            consoleKeyText(isKeyDown = true, repeatCount = 1, virtualKey = 0x26, character = '\u0000') shouldBe
                "\u001B[A"
        }

        test("translates the down arrow once per repeat") {
            consoleKeyText(isKeyDown = true, repeatCount = 2, virtualKey = 0x28, character = '\u0000') shouldBe
                "\u001B[B\u001B[B"
        }

        test("drops keys without a character that are not arrows") {
            consoleKeyText(isKeyDown = true, repeatCount = 1, virtualKey = 0x25, character = '\u0000') shouldBe ""
        }

        test("passes a control character through") {
            consoleKeyText(isKeyDown = true, repeatCount = 1, virtualKey = 0x43, character = '\u0003') shouldBe
                "\u0003"
        }
    }
})
