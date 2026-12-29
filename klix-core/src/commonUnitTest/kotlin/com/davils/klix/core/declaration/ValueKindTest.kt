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

private const val NOTHING: String = "nothing"
private const val SHOWN_SIZE: String = "[80, 24]"
private const val FROM_LEVEL: String = """in the environment variable "LEVEL""""
private const val LEVEL: String = "LEVEL"
private const val PATH: String = "--path"
private const val ROWS: String = "24"
private const val COLUMNS: String = "80"
private const val VERBOSE_SHORT: String = "-v"
private const val TOO_VERBOSE: String = """error: option "--verbose" is given more than 3 times"""
private const val VERBOSE: String = "--verbose"
private const val SIZE: String = "--size"
private const val COLOR: String = "--color"
private const val NO_COLOR: String = "--no-color"
private const val DEFINE: String = "--define"
private const val SMALL: String = "--small"
private const val LARGE: String = "--large"
private const val TAG: String = "--tag"
private const val MOST_VERBOSE: Int = 3

private val counting: CommandBuilder.() -> Unit = {
    val level by counted(VERBOSE, VERBOSE_SHORT, limit = MOST_VERBOSE) { fromEnvironment(LEVEL) }
    run { terminal.write(level.toString()) }
}

private val coloring: CommandBuilder.() -> Unit = {
    val isColored by flag(COLOR, "-c") {
        negatable()
        fromEnvironment("COLOR")
    }
    run { terminal.write(isColored.toString()) }
}

private val sizing: CommandBuilder.() -> Unit = {
    val size by several(SIZE, "-s", count = 2, type = Converters.int)
    run { terminal.write("${size ?: NOTHING}") }
}

private val defining: CommandBuilder.() -> Unit = {
    val definitions by pairs(DEFINE, "-D", type = Converters.int)
    run { terminal.write(definitions.toString()) }
}

private val choosing: CommandBuilder.() -> Unit = {
    val size by oneOf(SMALL to 1, LARGE to 2, default = 0) { fromEnvironment("SIZE") }
    run { terminal.write(size.toString()) }
}

private val implying: CommandBuilder.() -> Unit = {
    val color by defaulted(COLOR, "-c", default = "auto", type = Converters.choice("auto", "always", "never")) {
        impliedValue("always")
    }
    val rest by optionalArgument("rest", type = Converters.int)
    run { terminal.write("$color ${rest ?: NOTHING}") }
}

private fun splitting(environment: String? = null): CommandBuilder.() -> Unit = {
    val tags by multiple(TAG) {
        split(",")
        environment?.let(::fromEnvironment)
    }
    run { terminal.write(tags.toString()) }
}

private const val MANY_MORE: Int = 500

class ValueKindTest : FunSpec({
    context("a counted flag") {
        test("counts every time it is given") {
            ran("-vv", VERBOSE, declaration = counting).stdout shouldBe "3"
        }

        test("is zero when it is not given") {
            ran(declaration = counting).stdout shouldBe "0"
        }

        test("refuses more than its limit") {
            problemsOf("-vvvv", declaration = counting) shouldContainExactly
                listOf(TOO_VERBOSE)
        }

        test("takes the number from the environment, within the limit") {
            ran(environment = mapOf(LEVEL to "2"), declaration = counting).stdout shouldBe "2"
            problemsOf(environment = mapOf(LEVEL to "4"), declaration = counting) shouldContainExactly
                listOf(TOO_VERBOSE)
            problemsOf(environment = mapOf(LEVEL to "-1"), declaration = counting) shouldContainExactly
                listOf(TOO_VERBOSE)
        }
    }

    context("a negatable flag") {
        test("is turned off by its second name, over the environment") {
            ran(NO_COLOR, environment = mapOf("COLOR" to "true"), declaration = coloring).stdout shouldBe "false"
            ran(COLOR, declaration = coloring).stdout shouldBe "true"
        }

        test("refuses both names together") {
            problemsOf("-c", NO_COLOR, declaration = coloring) shouldContainExactly
                listOf("""error: "-c" and "--no-color" exclude each other""")
        }

        test("may repeat the same name") {
            ran(NO_COLOR, NO_COLOR, declaration = coloring).stdout shouldBe "false"
        }
    }

    context("an option with several values at once") {
        test("takes them together") {
            ran(SIZE, COLUMNS, ROWS, declaration = sizing).stdout shouldBe SHOWN_SIZE
            ran("$SIZE=80", ROWS, declaration = sizing).stdout shouldBe SHOWN_SIZE
            ran("-s80", ROWS, declaration = sizing).stdout shouldBe SHOWN_SIZE
        }

        test("is null when it is not given") {
            ran(declaration = sizing).stdout shouldBe NOTHING
        }

        test("refuses fewer values and a second time") {
            problemsOf(SIZE, COLUMNS, declaration = sizing) shouldContainExactly
                listOf("""error: option "--size" needs 2 values""")
            problemsOf(SIZE, "1", "2", SIZE, "3", "4", declaration = sizing) shouldContainExactly
                listOf("""error: option "--size" is given more than once""")
        }
    }

    context("pairs") {
        test("become a map in their order") {
            ran("-Da=1", DEFINE, "b=2", declaration = defining).stdout shouldBe "{a=1, b=2}"
        }

        test("refuse a text without a key or an equals sign") {
            problemsOf(DEFINE, "a", DEFINE, "=1", declaration = defining) shouldContainExactly listOf(
                """error: invalid value for "--define": "a" is not of the form key=value""",
                """error: invalid value for "--define": "=1" is not of the form key=value""",
            )
        }

        test("refuse a key that is given twice") {
            problemsOf(DEFINE, "a=1", DEFINE, "a=2", declaration = defining) shouldContainExactly
                listOf("""error: "--define" has the key "a" more than once""")
        }

        test("keep the key of a sensitive pair to themselves") {
            val problems = problemsOf(DEFINE, "hunter2=1", DEFINE, "hunter2=2") {
                pairs(DEFINE) { sensitive() }
                run {}
            }

            problems shouldContainExactly
                listOf("""error: invalid value for "--define": **** is not allowed""")
        }
    }

    context("flags that stand for values") {
        test("give the value of the one that is given") {
            ran(LARGE, declaration = choosing).stdout shouldBe "2"
            ran(declaration = choosing).stdout shouldBe "0"
        }

        test("refuse two of them") {
            problemsOf(SMALL, LARGE, declaration = choosing) shouldContainExactly
                listOf("""error: "--small" and "--large" exclude each other""")
        }

        test("take the name of a flag from the environment") {
            ran(environment = mapOf("SIZE" to "large"), declaration = choosing).stdout shouldBe "2"
            problemsOf(environment = mapOf("SIZE" to "huge"), declaration = choosing) shouldContainExactly listOf(
                """error: invalid value for "--small" in the environment variable "SIZE": "huge" """ +
                    "is not one of small, large",
            )
        }

        test("are null without a default") {
            val shown = ran {
                val size by oneOf(SMALL to 1, LARGE to 2)
                run { terminal.write("${size ?: NOTHING}") }
            }

            shown.stdout shouldBe NOTHING
        }
    }

    context("an option with an implied value") {
        test("takes only an attached value") {
            ran(COLOR, declaration = implying).stdout shouldBe "always nothing"
            ran("$COLOR=never", declaration = implying).stdout shouldBe "never nothing"
            ran("-cnever", declaration = implying).stdout shouldBe "never nothing"
            ran(COLOR, "7", declaration = implying).stdout shouldBe "always 7"
            ran(declaration = implying).stdout shouldBe "auto nothing"
        }

        test("is refused twice like any other") {
            problemsOf(COLOR, COLOR, declaration = implying) shouldContainExactly
                listOf("""error: option "--color" is given more than once""")
        }
    }

    context("a split value") {
        test("holds the parts of every text") {
            ran(TAG, "a,b", TAG, "c", declaration = splitting()).stdout shouldBe "[a, b, c]"
        }

        test("splits the environment too") {
            ran(environment = mapOf("TAGS" to "a,b"), declaration = splitting("TAGS")).stdout shouldBe "[a, b]"
        }

        test("may have as many parts as an option may be repeated, and not one more") {
            val most = List(Limits.MAX_REPEATS) { "a" }.joinToString(",")

            ran(TAG, most, declaration = splitting()).stderr shouldBe ""
            problemsOf(TAG, "$most,a", declaration = splitting()) shouldContainExactly
                listOf("""error: "--tag" has more than ${Limits.MAX_REPEATS} values""")
        }
    }

    context("unique values") {
        test("count once") {
            val shown = ran(TAG, "2", TAG, "1", TAG, "2") {
                val tags by unique(TAG, type = Converters.int)
                run { terminal.write(tags.toString()) }
            }

            shown.stdout shouldBe "[2, 1]"
        }
    }

    context("a derived default") {
        test("reads the values declared before it") {
            val declaration: CommandBuilder.() -> Unit = {
                val name by argument("name")
                val path by derived(PATH, default = { "out/$name" })
                run { terminal.write(path) }
            }

            ran("app", declaration = declaration).stdout shouldBe "out/app"
            ran("app", PATH, "x", declaration = declaration).stdout shouldBe "x"
        }

        test("ends the tool without its message when it fails") {
            val shown = ran {
                derived(PATH, default = { error("hunter2") })
                run {}
            }

            shown.stderr shouldBe """error: "tool" failed unexpectedly (IllegalStateException)""" + "\n"
        }
    }

    context("a counted flag whose number is refused") {
        test("is a problem and never a crash") {
            problemsOf(environment = mapOf(LEVEL to "abc"), declaration = counting) shouldContainExactly
                listOf("""error: invalid value for "--verbose" $FROM_LEVEL: "abc" is not a valid integer""")
            problemsOf("-vv") {
                counted(VERBOSE, VERBOSE_SHORT) { inRange(0..1) }
                run {}
            }.size shouldBe 1
        }

        test("stops a bundle at its limit") {
            problemsOf("-" + "v".repeat(Limits.MAX_REPEATS + MANY_MORE)) {
                counted(VERBOSE, VERBOSE_SHORT)
                run {}
            }.size shouldBe 1
        }
    }
})
