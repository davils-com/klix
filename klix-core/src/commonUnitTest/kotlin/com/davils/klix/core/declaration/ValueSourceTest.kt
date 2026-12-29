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
import com.davils.klix.core.ValueSource
import com.davils.klix.core.ValueSourceKey
import com.davils.klix.core.fixture.BrokenSource
import com.davils.klix.core.fixture.MapSource
import com.davils.klix.core.fixture.problemsOf
import com.davils.klix.core.fixture.ran
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotContain

private const val TAG_KEY: String = "init.tag"
private const val REMOTE: String = "remote"
private const val DRY_RUN_KEY: String = "init.dry-run"
private const val MODE_KEY: String = "init.mode"
private const val INIT: String = "init"
private const val DRY_RUN: String = "--dry-run"
private const val MODE: String = "--mode"
private const val TAG: String = "--tag"
private const val HUNTER: String = "hunter2"

private fun reading(vararg sources: ValueSource): CommandBuilder.() -> Unit = {
    sources.forEach(::source)
    environmentPrefix("DAVILS")
    command(INIT) {
        val mode by defaulted(MODE, "-m", default = "none")
        val tags by multiple(TAG)
        val isDry by flag(DRY_RUN) { noEnvironment() }
        run { terminal.write("$mode $tags $isDry") }
    }
}

private fun source(vararg values: Pair<String, List<String>>, name: String = "a.yaml"): MapSource =
    MapSource(name = name, values = values.toMap())

class ValueSourceTest : FunSpec({
    context("an environment prefix") {
        test("names the variable of every option") {
            val shown = ran(INIT, environment = mapOf("DAVILS_INIT_MODE" to "x"), declaration = reading())

            shown.stdout shouldBe "x [] false"
        }

        test("leaves out an option that refuses it") {
            val shown = ran(INIT, environment = mapOf("DAVILS_INIT_DRY_RUN" to "true"), declaration = reading())

            shown.stdout shouldBe "none [] false"
        }
    }

    context("a value source") {
        test("gives what neither the command line nor the environment does") {
            val source = source(MODE_KEY to listOf("source"), TAG_KEY to listOf("a", "b"))

            ran(INIT, declaration = reading(source)).stdout shouldBe "source [a, b] false"
            ran(INIT, MODE, "line", declaration = reading(source)).stdout shouldBe "line [a, b] false"
            ran(
                INIT,
                environment = mapOf("DAVILS_INIT_MODE" to "environment"),
                declaration = reading(source),
            ).stdout shouldBe "environment [a, b] false"
        }

        test("is asked in the order of the declaration, until one answers") {
            val first = source(MODE_KEY to listOf("first"))
            val second = source(MODE_KEY to listOf("second"), DRY_RUN_KEY to listOf("true"))

            ran(INIT, declaration = reading(first, second)).stdout shouldBe "first [] true"
            second.asked shouldContainExactly listOf(TAG_KEY, DRY_RUN_KEY)
        }

        test("is named in a problem") {
            problemsOf(INIT, declaration = reading(source(DRY_RUN_KEY to listOf("maybe")))) shouldContainExactly
                listOf(
                    """error: invalid value for "--dry-run" in the source "a.yaml": "maybe" """ +
                        "is not a boolean, expected one of true, false, yes, no, on, off, 1, 0",
                )
        }

        test("is asked no more after it failed, and its message is never shown") {
            val problems = problemsOf(INIT, declaration = reading(BrokenSource(HUNTER)))

            problems shouldContainExactly
                listOf("""error: the source "broken.yaml" could not be read for "--mode"""")
            problems.single() shouldNotContain HUNTER
        }

        test("may give one value only for an option with one, and no more than klix reads") {
            val several = source(MODE_KEY to listOf("a", "b"))
            val many = source(TAG_KEY to List(Limits.MAX_REPEATS + 1) { "a" })
            val most = source(TAG_KEY to List(Limits.MAX_REPEATS) { "a" })
            val long = source(MODE_KEY to listOf("a".repeat(Limits.MAX_ARGUMENT_LENGTH + 1)))

            problemsOf(INIT, declaration = reading(several)) shouldContainExactly
                listOf("""error: the source "a.yaml" gives more for "--mode" than klix reads""")
            problemsOf(INIT, declaration = reading(many)) shouldContainExactly
                listOf("""error: the source "a.yaml" gives more for "--tag" than klix reads""")
            problemsOf(INIT, declaration = reading(long)) shouldContainExactly
                listOf("""error: the source "a.yaml" gives more for "--mode" than klix reads""")
            ran(INIT, declaration = reading(most)).stderr shouldBe ""
        }
    }

    context("a key") {
        test("holds the command and the name of the option") {
            val key = ValueSourceKey(command = listOf(REMOTE, "add"), option = DRY_RUN)

            key.command shouldContainExactly listOf(REMOTE, "add")
            key.option shouldBe "dry-run"
            key.toString() shouldBe """ValueSourceKey("remote.add.dry-run")"""
            key shouldBe ValueSourceKey(command = listOf(REMOTE, "add"), option = DRY_RUN)
            key.hashCode() shouldBe ValueSourceKey(command = listOf(REMOTE, "add"), option = DRY_RUN).hashCode()
            key shouldNotBe ValueSourceKey(command = listOf(REMOTE), option = DRY_RUN)
        }
    }
})
