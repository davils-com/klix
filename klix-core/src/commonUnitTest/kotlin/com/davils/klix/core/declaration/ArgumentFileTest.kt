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
package com.davils.klix.core.declaration

import com.davils.klix.core.ArgumentFileReader
import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.Limits
import com.davils.klix.core.fixture.problemsOf
import com.davils.klix.core.fixture.ran
import com.davils.klix.core.internal.argumentsIn
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

private const val FILE: String = "@args"
private const val HUNTER: String = "hunter2"
private const val TOKEN: String = "--token"
private const val MANY: Int = 9

private fun reading(vararg files: Pair<String, String>): CommandBuilder.() -> Unit = {
    val texts = files.toMap()
    argumentFiles(ArgumentFileReader { path, _ -> texts.getValue(path) })
    val words by arguments("word", count = 0..Limits.MAX_REPEATS)
    run { terminal.write(words.toString()) }
}

private fun problemOf(text: String): String = "error: the argument file \"args\" $text"

class ArgumentFileTest : FunSpec({
    context("the text of an argument file") {
        val texts = listOf(
            "a b\tc\r\nd" to listOf("a", "b", "c", "d"),
            """'a b' "c d"""" to listOf("a b", "c d"),
            """a'b c'd""" to listOf("ab cd"),
            """'' "" """ to listOf("", ""),
            """a\ b \"c \\""" to listOf("a b", "\"c", "\\"),
            """"a\"b" 'c\d'""" to listOf("a\"b", "c\\d"),
            "# all\na # rest\nb#c" to listOf("a", "b#c"),
            "\uFEFFa" to listOf("a"),
            "" to emptyList(),
            "'a" to null,
            "a\\" to null,
        )
        withData(nameFn = { (text, _) -> "of the characters ${text.map { it.code }}" }, texts) { (text, expected) ->
            argumentsIn(text) shouldBe expected
        }
    }

    context("an argument file") {
        test("stands for its arguments, in their place") {
            ran("x", FILE, "y", declaration = reading("args" to "a 'b c'")).stdout shouldBe "[x, a, b c, y]"
        }

        test("is not read inside another one") {
            ran(FILE, declaration = reading("args" to "@other")).stdout shouldBe "[@other]"
        }

        test("is not read after a double dash, in the command line or in a file") {
            ran("--", FILE, declaration = reading()).stdout shouldBe "[@args]"
            ran(FILE, "@b", declaration = reading("args" to "a --")).stdout shouldBe "[a, @b]"
        }

        test("is not meant by a double or a lone mark") {
            ran("@@name", "@", declaration = reading()).stdout shouldBe "[@name, @]"
        }

        test("is nothing special without a reader") {
            val shown = ran(FILE) {
                val word by argument("word")
                run { terminal.write(word) }
            }

            shown.stdout shouldBe FILE
        }

        test("is refused when it cannot be read, without the reason") {
            val problems = problemsOf(FILE) {
                argumentFiles(ArgumentFileReader { _, _ -> error(HUNTER) })
                run {}
            }

            problems shouldContainExactly listOf(problemOf("could not be read"))
            problems.single() shouldNotContain HUNTER
        }

        test("is refused with an open quotation") {
            problemsOf(FILE, declaration = reading("args" to "'a")) shouldContainExactly
                listOf(problemOf("ends inside a quotation"))
        }

        test("is refused beyond its limit, which all files share") {
            val limit = Limits.MAX_ARGUMENT_FILE_LENGTH
            val full = "#".repeat(limit)
            val tooLong = listOf(problemOf("is longer than $limit characters"))

            ran(FILE, declaration = reading("args" to full)).stdout shouldBe "[]"
            problemsOf(FILE, declaration = reading("args" to "$full#")) shouldContainExactly tooLong
            problemsOf("@b", FILE, declaration = reading("b" to full, "args" to "a")) shouldContainExactly tooLong
        }

        test("cannot get past the limit of arguments") {
            val many = List(Limits.MAX_ARGUMENTS + 1) { "a" }.joinToString(" ")

            problemsOf(FILE, declaration = reading("args" to many)).single() shouldBe
                "error: the command line has ${Limits.MAX_ARGUMENTS + 1} arguments, more than ${Limits.MAX_ARGUMENTS}"
        }

        test("has a name that is safe to show") {
            val problems = problemsOf("@${HostileFragments.CLEAR_SCREEN}\nforged", declaration = reading())

            problems.size shouldBe 1
            isSafeToShow(problems.single()) shouldBe true
        }
    }

    context("the value of an option") {
        val valued: CommandBuilder.() -> Unit = {
            argumentFiles(ArgumentFileReader { path, _ -> mapOf("args" to TOKEN, "more" to "a b").getValue(path) })
            val token by optional(TOKEN) { sensitive() }
            val size by several("--size", count = 2)
            val words by arguments("word", count = 0..MANY)
            run { terminal.write(listOf(token, size, words).toString()) }
        }

        test("is never a file, so a secret with a mark is neither read nor shown") {
            ran(TOKEN, "@$HUNTER", declaration = valued).stdout shouldBe "[@hunter2, null, []]"
            ran("--size", "@a", "@@b", "@more", declaration = valued).stdout shouldBe "[null, [@a, @@b], [a, b]]"
        }

        test("does not end the files when it is a double dash") {
            ran(TOKEN, "--", "@more", declaration = valued).stdout shouldBe "[--, null, [a, b]]"
        }

        test("may follow an option that a file ends with") {
            ran(FILE, "x", declaration = valued).stdout shouldBe "[x, null, []]"
        }
    }

    test("a request for help wins over a file after it") {
        ran("--help", FILE, declaration = reading()).exitCode shouldBe CommandExitCodes.SUCCESS
    }
})
