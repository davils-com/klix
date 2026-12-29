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
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private const val MEMORY: String = "memory"
private const val S3: String = "s3"
private const val DISK: String = "disk"
private const val JSON: String = "--json"
private const val XML: String = "--xml"
private const val USER: String = "--user"
private const val PASSWORD: String = "--password"
private const val STORAGE: String = "--storage"
private const val BUCKET: String = "--bucket"
private const val CONTAINER: String = "--container"
private const val CACHE: String = "--cache"
private const val COLOR: String = "--color"
private const val THEME: String = "--theme"
private const val ROWS: String = "--rows"
private const val PATH: String = "--path"

private fun formats(isRequired: Boolean): CommandBuilder.() -> Unit = {
    val isJson by flag(JSON) { fromEnvironment("JSON") }
    val isXml by flag(XML)
    exclusive(JSON, XML, isRequired = isRequired)
    run { terminal.write("$isJson $isXml") }
}

private val signingIn: CommandBuilder.() -> Unit = {
    optional(USER)
    optional(PASSWORD) { fromEnvironment("PASSWORD") }
    together(USER, PASSWORD)
    run { terminal.write("ok") }
}

private val storing: CommandBuilder.() -> Unit = {
    val storage by defaulted(STORAGE, default = DISK, type = Converters.choice(DISK, S3, MEMORY))
    val bucket by required(BUCKET)
    val path by required(PATH)
    val region by defaulted("--region", default = "eu")
    onlyWith(option = STORAGE, value = S3, BUCKET, "--region")
    onlyWith(option = STORAGE, value = DISK, PATH)
    run {
        if (storage == S3) terminal.write("$bucket in $region")
        if (storage == DISK) terminal.write(path)
        if (storage == MEMORY) terminal.write(bucket)
    }
}

class OptionRuleTest : FunSpec({
    context("options that exclude each other") {
        test("may be given alone or not at all") {
            ran(JSON, declaration = formats(isRequired = false)).stdout shouldBe "true false"
            ran(declaration = formats(isRequired = false)).stdout shouldBe "false false"
        }

        test("are refused together, wherever they come from") {
            val problem = """error: "--json", "--xml" exclude each other"""

            problemsOf(JSON, XML, declaration = formats(isRequired = false)) shouldContainExactly listOf(problem)
            problemsOf(
                XML,
                environment = mapOf("JSON" to "true"),
                declaration = formats(isRequired = false),
            ) shouldContainExactly listOf(problem)
        }

        test("do not count a flag that is off") {
            val shown = ran(
                XML,
                environment = mapOf("JSON" to "false"),
                declaration = formats(isRequired = false),
            )

            shown.stdout shouldBe "false true"
        }

        test("may need one of them") {
            problemsOf(declaration = formats(isRequired = true)) shouldContainExactly
                listOf("""error: one of "--json", "--xml" is needed""")
        }
    }

    context("an option that needs others") {
        test("is refused without them") {
            val declaration: CommandBuilder.() -> Unit = {
                optional(USER)
                optional(PASSWORD)
                requires(USER, PASSWORD)
                run { terminal.write("ok") }
            }

            problemsOf(USER, "a", declaration = declaration) shouldContainExactly
                listOf("""error: option "--user" needs "--password"""")
            ran(PASSWORD, "a", declaration = declaration).stdout shouldBe "ok"
            ran(USER, "a", PASSWORD, "b", declaration = declaration).stdout shouldBe "ok"
        }
    }

    context("options that stand together") {
        test("are refused when some are missing") {
            problemsOf(USER, "a", declaration = signingIn) shouldContainExactly
                listOf("""error: "--user", "--password" are given together or not at all""")
        }

        test("may come from different places, or not at all") {
            ran(USER, "a", environment = mapOf("PASSWORD" to "b"), declaration = signingIn).stdout shouldBe "ok"
            ran(declaration = signingIn).stdout shouldBe "ok"
        }
    }

    context("options that belong to a choice") {
        test("are required only with it") {
            problemsOf(STORAGE, S3, declaration = storing) shouldContainExactly
                listOf("""error: missing option "--bucket"""")
            ran(STORAGE, S3, BUCKET, "b", declaration = storing).stdout shouldBe "b in eu"
        }

        test("follow the default of the choice") {
            problemsOf(declaration = storing) shouldContainExactly listOf("""error: missing option "--path"""")
            ran(PATH, "x", declaration = storing).stdout shouldBe "x"
        }

        test("are refused without it") {
            problemsOf(PATH, "x", BUCKET, "b", declaration = storing) shouldContainExactly
                listOf("""error: option "--bucket" is only allowed with "--storage s3"""")
        }

        test("add no second problem when the choice itself is wrong") {
            problemsOf(STORAGE, "tape", BUCKET, "b", declaration = storing) shouldContainExactly
                listOf("""error: invalid value for "--storage": "tape" is not one of disk, s3, memory""")
        }

        test("cannot be read when the choice was not made") {
            ran(STORAGE, MEMORY, declaration = storing).stderr shouldBe
                """error: "tool" failed unexpectedly (IllegalStateException)""" + "\n"
        }
    }

    context("options tied to a choice") {
        test("do not compute their default without it") {
            val publishing: CommandBuilder.() -> Unit = {
                defaulted(STORAGE, default = DISK, type = Converters.choice(DISK, S3))
                val bucket by required(BUCKET)
                derived("--url", default = { "https://$bucket" })
                onlyWith(STORAGE, value = S3, BUCKET, "--url")
                run { terminal.write("ran") }
            }

            ran(declaration = publishing).stdout shouldBe "ran"
        }

        test("belong to a choice under each of their names") {
            val naming: CommandBuilder.() -> Unit = {
                defaulted(STORAGE, default = S3, type = Converters.choice(MEMORY, S3))
                val place by required(BUCKET, CONTAINER)
                onlyWith(STORAGE, value = S3, BUCKET)
                onlyWith(STORAGE, value = MEMORY, CONTAINER)
                run { terminal.write(place) }
            }

            ran(STORAGE, MEMORY, CONTAINER, "c", declaration = naming).stdout shouldBe "c"
        }

        test("name the switch they belong to") {
            val switching: CommandBuilder.() -> Unit = {
                flag(CACHE)
                flag(COLOR) { negatable() }
                oneOf("--small" to 1, "--large" to 2, default = 1)
                optional(PATH)
                optional(THEME)
                optional(ROWS)
                onlyWith(CACHE, value = false, PATH)
                onlyWith(COLOR, value = false, THEME)
                onlyWith("--small", value = 2, ROWS)
                run { terminal.write("ran") }
            }

            ran(PATH, "x", declaration = switching).stdout shouldBe "ran"
            problemsOf(CACHE, PATH, "x", COLOR, THEME, "x", ROWS, "1", declaration = switching)
                .shouldContainExactly(
                    """error: option "--path" is only allowed without "--cache"""",
                    """error: option "--theme" is only allowed with "--no-color"""",
                    """error: option "--rows" is only allowed with "--large"""",
                )
        }
    }

    test("a rule that needs others refuses one that prompts") {
        refusalsOf {
            optional(USER)
            optional(PASSWORD) { prompt("Password") }
            requires(USER, PASSWORD)
            run {}
        } shouldContainExactly listOf("""Command "tool" has a rule for "--password", which prompts""")
    }
})
