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

private const val THREE_BYTES: Int = 3

class Utf8DecoderTest : FunSpec({
    context("decoded") {
        test("keeps the first byte of a character until the rest arrives") {
            val decoder = Utf8Decoder()
            val bytes = "é".encodeToByteArray()

            decoder.decoded(bytes.copyOfRange(fromIndex = 0, toIndex = 1)) shouldBe ""
            decoder.decoded(bytes.copyOfRange(fromIndex = 1, toIndex = bytes.size)) shouldBe "é"
        }

        test("keeps three bytes of a four byte character") {
            val decoder = Utf8Decoder()
            val bytes = "\uD83D\uDE00".encodeToByteArray()

            decoder.decoded(bytes.copyOfRange(fromIndex = 0, toIndex = THREE_BYTES)) shouldBe ""
            decoder.decoded(bytes.copyOfRange(fromIndex = THREE_BYTES, toIndex = bytes.size)) shouldBe "\uD83D\uDE00"
        }

        test("decodes text around a split character") {
            val decoder = Utf8Decoder()
            val bytes = "aé".encodeToByteArray()

            decoder.decoded(bytes.copyOfRange(fromIndex = 0, toIndex = 2)) shouldBe "a"
            decoder.decoded(bytes.copyOfRange(fromIndex = 2, toIndex = bytes.size)) shouldBe "é"
        }

        test("replaces an invalid byte") {
            Utf8Decoder().decoded(byteArrayOf(0xFF.toByte())) shouldBe "\uFFFD"
        }

        test("does not hold back a lone continuation byte") {
            Utf8Decoder().decoded(byteArrayOf(0x80.toByte())) shouldBe "\uFFFD"
        }

        test("decodes an empty chunk to nothing") {
            Utf8Decoder().decoded(ByteArray(0)) shouldBe ""
        }
    }
})
