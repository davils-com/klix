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
package com.davils.klix.core

import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.klix.core.fixture.executed
import com.davils.klix.core.fixture.prompting
import com.davils.kore.core.arguments.conversion.ConversionException
import com.davils.kore.core.arguments.conversion.Converter
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.property.Arb
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.constant
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private const val MARKER: String = "s3cr3t"
private const val TOKEN: String = "--token"
private const val TOKEN_VARIABLE: String = "VAULT_TOKEN"
private const val TYPED_ANSWER: String = "typed"
private const val QUESTION: String = "Token"

private val refusingEverything: Converter<String> = Converter { raw -> throw ConversionException("is not $raw") }

private val secrets: Arb<String> = Arb.choice(
    Arb.string(),
    Arb.constant(HostileFragments.CLEAR_SCREEN),
    Arb.constant(HostileFragments.FORGED_LOG_LINE),
    Arb.constant(HostileFragments.RIGHT_TO_LEFT_OVERRIDE),
    Arb.constant(HostileFragments.LONE_HIGH_SURROGATE),
)

private fun marked(fragment: String): String = "$MARKER$fragment"

private val typedSecrets: Arb<String> = Arb.string(minSize = 4).map { fragment -> marked(fragment) }

private val vault: Cli = cli("vault") {
    val token by optional(TOKEN, type = refusingEverything) {
        sensitive()
        fromEnvironment(TOKEN_VARIABLE)
    }
    command("open") { run { terminal.write(token.orEmpty()) } }
    command("seal") {
        val key by optional("--key") { sensitive() }
        run { terminal.write(key.orEmpty()) }
    }
}

class SecrecyPropertyTest : FunSpec({
    test("a refused sensitive value is never shown, however often and wherever it is given") {
        checkAll(secrets) { fragment ->
            val secret = marked(fragment)
            val argvs = listOf(
                listOf(TOKEN, secret, "open"),
                listOf(TOKEN, secret, TOKEN, secret, "open"),
                listOf("$TOKEN=$secret", "open"),
                listOf("--tokn", secret, "open"),
                listOf("open", TOKEN, secret),
                listOf("--key", secret, "seal"),
                listOf("seal", "--kye", secret),
            )
            for (argv in argvs) {
                val terminal = RecordingTerminal()
                vault.execute(argv = argv, environment = mapOf(TOKEN_VARIABLE to secret), terminal = terminal)
                val shown = terminal.stdout + terminal.stderr

                shown shouldNotContain MARKER
                shown.lines().all { line -> isSafeToShow(line) } shouldBe true
            }
        }
    }

    test("a refused sensitive value from the environment is never shown") {
        checkAll(secrets) { fragment ->
            val terminal = RecordingTerminal()
            vault.execute(
                argv = emptyList(),
                environment = mapOf(TOKEN_VARIABLE to marked(fragment)),
                terminal = terminal,
            )

            terminal.stderr shouldNotContain MARKER
        }
    }

    test("a sensitive value typed into its prompt is never shown") {
        checkAll(typedSecrets) { secret ->
            val tokens = mutableListOf<String>()

            val execution = executed(prompting(listOf(secret, "\r"))) {
                val token by required(TOKEN) {
                    sensitive()
                    prompt(QUESTION)
                }
                run { tokens += token }
            }

            tokens shouldBe listOf(secret)
            execution.stdout.contains(MARKER) shouldBe false
            execution.stderr.contains(MARKER) shouldBe false
        }
    }

    test("the default of a sensitive prompted value is never shown, whether something is typed or not") {
        checkAll(secrets) { fragment ->
            val default = marked(fragment)
            val answers = mapOf(listOf("\r") to default, listOf(TYPED_ANSWER, "\r") to TYPED_ANSWER)
            for ((typed, answer) in answers) {
                val tokens = mutableListOf<String>()

                val execution = executed(prompting(typed)) {
                    val token by defaulted(TOKEN, default = default) {
                        sensitive()
                        prompt(QUESTION)
                    }
                    run { tokens += token }
                }

                tokens shouldBe listOf(answer)
                execution.stdout.contains(MARKER) shouldBe false
                execution.stderr.contains(MARKER) shouldBe false
            }
        }
    }

    test("a sensitive value that its converter refuses in a prompt is never shown") {
        checkAll(secrets) { fragment ->
            val execution = executed(prompting(listOf(marked(fragment), "\r"))) {
                required(TOKEN, type = refusingEverything) {
                    sensitive()
                    prompt(QUESTION)
                }
                run {}
            }

            execution.exitCode shouldBe CommandExitCodes.CANCELLED
            execution.stdout.contains(MARKER) shouldBe false
            execution.stderr.contains(MARKER) shouldBe false
        }
    }
})
