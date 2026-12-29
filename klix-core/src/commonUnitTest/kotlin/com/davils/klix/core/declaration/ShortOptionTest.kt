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

import com.davils.klix.core.fixture.problemsOf
import com.davils.klix.core.fixture.ran
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private const val NOTHING: String = "nothing"

private val archive: CommandBuilder.() -> Unit = {
    val isCreating by flag("--create", "-c")
    val isZipped by flag("--gzip", "-z")
    val file by optional("--file", "-f")
    run { terminal.write("$isCreating $isZipped ${file ?: NOTHING}") }
}

class ShortOptionTest : FunSpec({
    context("short options") {
        val lines = listOf(
            listOf("-c", "-z") to "true true nothing",
            listOf("-cz") to "true true nothing",
            listOf("-fa.tar") to "false false a.tar",
            listOf("-f=a.tar") to "false false a.tar",
            listOf("-f==a") to "false false =a",
            listOf("-f=") to "false false ",
            listOf("-czfa.tar") to "true true a.tar",
            listOf("-czf", "a.tar") to "true true a.tar",
            listOf("-fcz") to "false false cz",
        )
        withData(nameFn = { (argv, _) -> "are read in $argv" }, lines) { (argv, expected) ->
            ran(argv, declaration = archive).stdout shouldBe expected
        }

        test("end with the help when one of them asks for it") {
            ran("-ch", declaration = archive).stdout.startsWith("Usage: tool") shouldBe true
        }
    }

    context("a bundle") {
        test("shows only the letter that is unknown, never what follows it") {
            problemsOf("-cxsecret", declaration = archive) shouldContainExactly
                listOf("""error: unknown option "-x"; did you mean "-c"?""")
        }

        test("hides the word after an unknown letter at its end") {
            problemsOf("-cx", "secret", declaration = archive).last() shouldBe
                """error: unexpected argument after the unknown option "-x""""
        }

        test("refuses a value for a flag") {
            problemsOf("-c=no", declaration = archive) shouldContainExactly
                listOf("""error: flag "-c" takes no value""")
        }
    }
})
