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

import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.ValueSource
import com.davils.klix.core.ValueSourceKey
import com.davils.klix.core.fixture.problemsOf
import com.davils.klix.core.fixture.ran
import com.davils.kore.core.arguments.conversion.Converter
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private const val HUNTER: String = "hunter2"
private const val SIZE: String = "--size"

private val nameless: ValueSource = object : ValueSource {
    override val name: String get() = error(HUNTER)

    override suspend fun read(key: ValueSourceKey): List<String> = listOf("x")
}

private val typeless: Converter<Any> = object : Converter<Any> {
    override val typeName: String get() = error(HUNTER)

    override fun convert(raw: String): Any = error(HUNTER)
}

private val textless: Any = object {
    override fun toString(): String = error(HUNTER)
}

class ContainmentTest : FunSpec({
    test("a source without a readable name still gives its values") {
        ran {
            source(nameless)
            val name by optional("--name")
            run { terminal.write(name.orEmpty()) }
        }.stdout shouldBe "x"
    }

    test("a converter without a readable type name is a problem and never a crash") {
        problemsOf(SIZE, "1") {
            optional(SIZE, type = typeless)
            run {}
        } shouldContainExactly listOf("""error: invalid value for "--size": "1" could not be read as value""")
    }

    test("a default without a readable text does not break the help") {
        val shown = ran("--help") {
            defaulted(SIZE, default = textless, type = typeless)
            run {}
        }

        shown.exitCode shouldBe CommandExitCodes.SUCCESS
        shown.stdout shouldContain "--size <value>"
    }

    test("a check that refuses how often a flag is given is a problem") {
        problemsOf("-vv") {
            counted("--verbose", "-v") { check("is too much") { count -> count < 2 } }
            run {}
        } shouldContainExactly listOf("""error: invalid value for "--verbose": "2" is too much""")
    }
})
