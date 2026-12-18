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

class RawInputTest : FunSpec({
    context("inputChunk") {
        test("hands out the decoded text of a read") {
            inputChunk(bytes = "a\u001B[B".encodeToByteArray(), decoder = Utf8Decoder()) shouldBe "a\u001B[B"
        }

        test("hands out nothing while a character is unfinished") {
            val decoder = Utf8Decoder()
            val bytes = "é".encodeToByteArray()

            inputChunk(bytes = bytes.copyOfRange(fromIndex = 0, toIndex = 1), decoder = decoder) shouldBe null
            inputChunk(bytes = bytes.copyOfRange(fromIndex = 1, toIndex = bytes.size), decoder = decoder) shouldBe "é"
        }

        test("hands out Ctrl+D for a read of no bytes") {
            inputChunk(bytes = ByteArray(0), decoder = Utf8Decoder()) shouldBe "\u0004"
        }
    }
})
