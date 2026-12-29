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
import com.davils.klix.core.fixture.refusalsOf
import com.davils.kore.core.arguments.conversion.Converters
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

private const val SECRET: String = "hunter2"
private const val TOKEN: String = "--token"
private const val MISTYPED: String = "--tokn"
private const val BUILD: String = "build"

private val counting: CommandBuilder.() -> Unit = {
    optional(TOKEN) { sensitive() }
    argument("count", type = Converters.int)
    argument("mode", type = Converters.choice("hunter1", "x"))
    run {}
}

private val building: CommandBuilder.() -> Unit = {
    optional(TOKEN) {
        sensitive()
        impliedValue("")
    }
    command(BUILD) { run {} }
}

private val wrapping: CommandBuilder.() -> Unit = {
    optional(TOKEN) { sensitive() }
    arguments("rest", type = Converters.int) { takesUnknownOptions() }
    run {}
}

class SecretTest : FunSpec({
    context("a word that may be a secret is not shown") {
        val lines = listOf(
            "after a mistyped option, as an argument" to (counting to listOf(MISTYPED, SECRET)),
            "after a mistyped option, as a later argument" to (counting to listOf(MISTYPED, "1", SECRET)),
            "after a mistyped option, as one argument too many" to
                (counting to listOf("1", "x", MISTYPED, "my", SECRET)),
            "after the value of a sensitive option" to (counting to listOf(TOKEN, "my", SECRET)),
            "after a sensitive option without a value" to (building to listOf(TOKEN, SECRET)),
            "attached to an option that is passed on" to (wrapping to listOf("$MISTYPED=$SECRET")),
        )
        withData(nameFn = { (name, _) -> name }, lines) { (_, line) ->
            val (declaration, argv) = line

            val shown = ran(argv, declaration = declaration).stderr

            shown shouldContain "error: "
            shown shouldNotContain "unter"
        }
    }

    test("a word that is no secret is still shown") {
        problemsOf("1x", "x", declaration = counting) shouldContainExactly
            listOf("""error: invalid value for "<count>": "1x" is not a valid integer""")
        problemsOf("$TOKEN=x", "biuld", declaration = building).single() shouldContain "did you mean"
    }

    test("the help does not list the choices of a sensitive option") {
        ran("--help") {
            optional("--pin", type = Converters.choice(SECRET, "x")) { sensitive() }
            run {}
        }.stdout shouldNotContain SECRET
    }

    test("a sensitive flag cannot ask a question") {
        refusalsOf {
            flag("--fips") {
                sensitive()
                prompt("FIPS?")
            }
            run {}
        } shouldBe listOf(
            """Command "tool" declares a question for "--fips", a sensitive flag, whose answer would show""",
        )
    }
})
