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
import io.kotest.property.Arb
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private const val CONTROL_INTRODUCER: String = "\u001B["
private const val LIMIT_PARAMETERS: Int = 14
private const val PAST_LIMIT_PARAMETERS: Int = 20
private const val FIRST_PRINTABLE: Char = '\u0020'
private const val MAX_WHOLE_LENGTH: Int = 16

private val interestingCodepoints: List<Int> = listOf(
    0x1B, 0x5B, 0x4F, 0x41, 0x42, 0x43, 0x3B, 0x31, 0x78, 0x20, 0x0D, 0x0A, 0x7F, 0x08, 0x03, 0x04, 0x09, 0x07,
    0x00, 0x1F, 0x80, 0x9B, 0x9F, 0xE9, 0x1F600,
)

private val interestingStrings: Arb<String> = Arb.string(
    minSize = 0,
    maxSize = MAX_WHOLE_LENGTH,
    codepoints = Arb.element(interestingCodepoints).map { value -> Codepoint(value) },
)

private fun mergedText(keys: List<Key>): List<Key> = keys.fold(emptyList(), ::withMerged)

private fun withMerged(merged: List<Key>, key: Key): List<Key> {
    val last = merged.lastOrNull()
    val isTextAfterText = last != null && last.kind == KeyKind.TEXT && key.kind == KeyKind.TEXT
    if (!isTextAfterText) return merged + key
    return merged.dropLast(1) + Key.text(last.text + key.text)
}

private val deleteThroughC1: CharRange = '\u007F'..'\u009F'

class KeyDecoderTest : FunSpec({
    context("decoded") {
        test("reads Enter from a carriage return and a line feed") {
            KeyDecoder().decoded("\r") shouldBe listOf(Key.ENTER)
            KeyDecoder().decoded("\n") shouldBe listOf(Key.ENTER)
        }

        test("reads Backspace from delete and from backspace") {
            KeyDecoder().decoded("\u007F") shouldBe listOf(Key.BACKSPACE)
            KeyDecoder().decoded("\b") shouldBe listOf(Key.BACKSPACE)
        }

        test("reads Ctrl+C as an interrupt and Ctrl+D as the end of input") {
            KeyDecoder().decoded("\u0003") shouldBe listOf(Key.INTERRUPT)
            KeyDecoder().decoded("\u0004") shouldBe listOf(Key.END_OF_INPUT)
        }

        test("reads the arrows in both encodings") {
            KeyDecoder().decoded("\u001B[A") shouldBe listOf(Key.UP)
            KeyDecoder().decoded("\u001BOA") shouldBe listOf(Key.UP)
            KeyDecoder().decoded("\u001B[B") shouldBe listOf(Key.DOWN)
            KeyDecoder().decoded("\u001BOB") shouldBe listOf(Key.DOWN)
        }

        test("drops sequences it does not know") {
            KeyDecoder().decoded("\u001B[C") shouldBe emptyList()
            KeyDecoder().decoded("\u001B[1;5D") shouldBe emptyList()
            KeyDecoder().decoded("\u001B[200~") shouldBe emptyList()
            KeyDecoder().decoded("\u001BOC") shouldBe emptyList()
        }

        test("reads a run of text as one key") {
            KeyDecoder().decoded("my-app") shouldBe listOf(Key.text("my-app"))
        }

        test("splits a paste of two lines into text and Enter") {
            KeyDecoder().decoded("ab\rcd") shouldBe listOf(Key.text("ab"), Key.ENTER, Key.text("cd"))
        }

        test("drops Tab, the bell and C1 controls") {
            KeyDecoder().decoded("a\tb\u0007c") shouldBe listOf(Key.text("abc"))
            KeyDecoder().decoded("a\u0080b\u009Fc") shouldBe listOf(Key.text("abc"))
        }

        test("keeps a surrogate pair intact") {
            KeyDecoder().decoded("a\uD83D\uDE00") shouldBe listOf(Key.text("a\uD83D\uDE00"))
        }

        test("keeps a sequence split after the escape for the next chunk") {
            val decoder = KeyDecoder()

            decoder.decoded("\u001B") shouldBe emptyList()
            decoder.decoded("[B") shouldBe listOf(Key.DOWN)
        }

        test("keeps a sequence split after the bracket for the next chunk") {
            val decoder = KeyDecoder()

            decoder.decoded(CONTROL_INTRODUCER) shouldBe emptyList()
            decoder.decoded("B") shouldBe listOf(Key.DOWN)
        }

        test("keeps a sequence split among its parameters for the next chunk") {
            val decoder = KeyDecoder()

            decoder.decoded("\u001B[1;") shouldBe emptyList()
            decoder.decoded("5D") shouldBe emptyList()
            decoder.decoded("x") shouldBe listOf(Key.text("x"))
        }

        test("keeps a sequence split after the single shift for the next chunk") {
            val decoder = KeyDecoder()

            decoder.decoded("a\u001BO") shouldBe listOf(Key.text("a"))
            decoder.decoded("A") shouldBe listOf(Key.UP)
        }

        test("drops an unfinished sequence that grows past sixteen characters") {
            val decoder = KeyDecoder()

            decoder.decoded(CONTROL_INTRODUCER + "1".repeat(PAST_LIMIT_PARAMETERS)) shouldBe emptyList()
            decoder.decoded("A") shouldBe listOf(Key.text("A"))
        }

        test("keeps an unfinished sequence of exactly sixteen characters") {
            val decoder = KeyDecoder()

            decoder.decoded(CONTROL_INTRODUCER + "1".repeat(LIMIT_PARAMETERS)) shouldBe emptyList()
            decoder.decoded("A") shouldBe emptyList()
        }

        test("drops only the escape before a letter") {
            KeyDecoder().decoded("\u001Bx") shouldBe listOf(Key.text("x"))
        }

        test("ends a malformed sequence at the byte that breaks it") {
            KeyDecoder().decoded("\u001B[1\u0003") shouldBe listOf(Key.INTERRUPT)
        }

        test("reads text again after an unfinished sequence was completed") {
            val decoder = KeyDecoder()

            decoder.decoded(CONTROL_INTRODUCER) shouldBe emptyList()
            decoder.decoded("Bok") shouldBe listOf(Key.DOWN, Key.text("ok"))
        }

        test("decodes input split at any point as if it came whole") {
            checkAll(interestingStrings) { input ->
                val whole = mergedText(KeyDecoder().decoded(input))

                for (split in 0..input.length) {
                    val decoder = KeyDecoder()
                    val first = decoder.decoded(input.substring(startIndex = 0, endIndex = split))
                    val second = decoder.decoded(input.substring(startIndex = split))

                    mergedText(first + second) shouldBe whole
                }
            }
        }

        test("keeps a lone escape for a letter in the next chunk") {
            val decoder = KeyDecoder()

            decoder.decoded("\u001B") shouldBe emptyList()
            decoder.decoded("x") shouldBe listOf(Key.text("x"))
        }

        test("never gives text with a control character or an empty text") {
            checkAll(interestingStrings) { chunk ->
                val keys = KeyDecoder().decoded(chunk)
                val texts = keys.filter { key -> key.kind == KeyKind.TEXT }

                texts.all { key -> key.text.isNotEmpty() } shouldBe true
                texts.all { key -> key.text.none { it < FIRST_PRINTABLE || it in deleteThroughC1 } } shouldBe true
            }
        }
    }

    context("Key") {
        test("equals a key of the same kind and text") {
            Key.text("a") shouldBe Key.text("a")
            Key.text("a").hashCode() shouldBe Key.text("a").hashCode()
        }

        test("differs by kind and by text") {
            (Key.text("a") == Key.text("b")) shouldBe false
            (Key.UP == Key.DOWN) shouldBe false
            Key.UP.equals("UP") shouldBe false
        }

        test("describes itself") {
            Key.text("a").toString() shouldBe "Key(kind=TEXT, text=a)"
        }
    }
})
