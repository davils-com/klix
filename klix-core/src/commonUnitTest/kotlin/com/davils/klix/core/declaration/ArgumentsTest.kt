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

import com.davils.klix.core.Limits
import com.davils.klix.core.fixture.problemsOf
import com.davils.klix.core.fixture.ran
import com.davils.kore.core.arguments.conversion.Converters
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private val copying: CommandBuilder.() -> Unit = {
    val sources by arguments("source")
    val target by argument("target")
    run { terminal.write("$sources to $target") }
}

private fun counted(count: IntRange): CommandBuilder.() -> Unit = {
    val numbers by arguments("number", type = Converters.int, count = count)
    run { terminal.write(numbers.toString()) }
}

class ArgumentsTest : FunSpec({
    context("an argument with several values") {
        test("leaves the last word to the argument after it") {
            ran("a", "b", "c", declaration = copying).stdout shouldBe "[a, b] to c"
        }

        test("names what is missing") {
            problemsOf("a", declaration = copying) shouldContainExactly
                listOf("""error: missing argument "<target>"""")
            problemsOf(declaration = copying) shouldContainExactly
                listOf("""error: missing argument "<source>"""", """error: missing argument "<target>"""")
        }

        test("may be empty when its count allows it") {
            ran(declaration = counted(0..2)).stdout shouldBe "[]"
        }

        test("takes no fewer and no more than its count") {
            ran("1", "2", declaration = counted(2..2)).stdout shouldBe "[1, 2]"
            problemsOf("1", declaration = counted(2..2)) shouldContainExactly
                listOf("""error: argument "<number>" needs at least 2 values""")
            problemsOf("1", "2", "3", declaration = counted(2..2)) shouldContainExactly
                listOf("""error: unexpected argument "3"""")
        }

        test("takes as many words as klix reads, and not one more") {
            val most = List(Limits.MAX_REPEATS) { "1" }

            ran(most, declaration = counted(1..Limits.MAX_REPEATS)).stderr shouldBe ""
            problemsOf(most + "1", declaration = counted(1..Limits.MAX_REPEATS)) shouldContainExactly
                listOf("""error: unexpected argument "1"""")
        }

        test("refuses each word that cannot be converted") {
            problemsOf("1", "x", "y", declaration = counted(1..MANY)).size shouldBe 2
        }
    }

    context("an argument that takes unknown options") {
        val passing: CommandBuilder.() -> Unit = {
            val isQuiet by flag(QUIET, "-q")
            val level by optional("--level", "-l")
            val rest by arguments("argument", count = 0..Limits.MAX_REPEATS) { takesUnknownOptions() }
            run { terminal.write("$isQuiet ${level ?: NOTHING} $rest") }
        }

        test("holds them in their order") {
            ran("-x", "--name=a", "b", QUIET, "-l5", declaration = passing).stdout shouldBe
                "true 5 [-x, --name=a, b]"
        }

        test("holds a bundle as a whole when one of its letters is unknown") {
            ran("-qx", declaration = passing).stdout shouldBe "false nothing [-qx]"
        }

        test("holds everything after a double dash") {
            ran("--", QUIET, "-h", declaration = passing).stdout shouldBe "false nothing [--quiet, -h]"
        }
    }

    context("arguments that are split") {
        val splitting: CommandBuilder.() -> Unit = {
            val points by arguments("point", type = Converters.int, count = 2..2) { split(",") }
            run { terminal.write(points.toString()) }
        }

        test("are counted after they were split") {
            ran("1,2", declaration = splitting).stdout shouldBe "[1, 2]"
            problemsOf("1,2", "3,4", declaration = splitting) shouldContainExactly
                listOf("""error: argument "<point>" takes at most 2 values""")
        }

        test("pass on an unknown option, but never a declared flag with a value") {
            val passing: CommandBuilder.() -> Unit = {
                flag("--verbose", "-v")
                val rest by arguments("rest", count = 0..1) { takesUnknownOptions() }
                run { terminal.write(rest.toString()) }
            }

            ran("-x=3", declaration = passing).stdout shouldBe "[-x=3]"
            ran("-=3", declaration = passing).stdout shouldBe "[-=3]"
            problemsOf("-v=3", declaration = passing) shouldContainExactly
                listOf("""error: flag "-v" takes no value""")
        }
    }
})

private const val NOTHING: String = "nothing"
private const val QUIET: String = "--quiet"
private const val MANY: Int = 9
