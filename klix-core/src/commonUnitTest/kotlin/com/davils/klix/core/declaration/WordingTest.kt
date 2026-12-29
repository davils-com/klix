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

import com.davils.klix.core.Message
import com.davils.klix.core.cli
import com.davils.klix.core.fixture.executed
import com.davils.klix.core.fixture.problemsOf
import com.davils.klix.core.fixture.prompting
import com.davils.klix.core.fixture.ran
import com.davils.klix.core.fixture.refusalsOf
import com.davils.klix.core.fixture.withoutOwnSequences
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith

private const val PORT: String = "--port"

private val german: CommandBuilder.() -> Unit = {
    wording {
        translate(Message.USAGE, "Aufruf")
        translate(Message.OPTIONS, "Optionen")
        translate(Message.HELP_DESCRIPTION, "Zeigt diese Hilfe")
        translate(Message.ERROR_LABEL, "Fehler:")
        translate(Message.UNKNOWN_OPTION, "die Option {option} gibt es nicht")
        translate(Message.SUGGESTION, "{problem}, gemeint war {candidate}")
        translate(Message.SEE_HELP, "{command} zeigt die Hilfe.")
        translate(Message.CANCELLED, "abgebrochen")
    }
    optional(PORT) { prompt("Port") }
    run {}
}

class WordingTest : FunSpec({
    test("speaks for klix in help and problems") {
        cli("tool", german).help() shouldStartWith """
            |Aufruf: tool [options]
            |
            |Optionen:
            |
        """.trimMargin()
        ran("--prot", declaration = german).stderr shouldBe """
            |Fehler: die Option "--prot" gibt es nicht, gemeint war "--port"
            |
            |"tool --help" zeigt die Hilfe.
            |
        """.trimMargin()
    }

    test("speaks for klix at a prompt") {
        executed(prompting(listOf("\u0003")), declaration = german).stderr shouldBe "Fehler: abgebrochen\n"
    }

    test("speaks for klix in the prompts of an action") {
        val execution = executed(prompting(listOf("y", "\r", "\r"))) {
            wording {
                translate(Message.YES, "ja")
                translate(Message.NOTHING_CHOSEN, "nichts")
                translate(Message.SELECT_HINT, "Pfeile")
                translate(Message.TYPING_HIDDEN, "(verdeckt)")
            }
            run {
                confirm("Weiter?", default = false)
                multiSelect("Teile", choices = listOf("a"), default = emptyList())
                select("Teil", choices = listOf("a"), default = null)
                secret("Kennwort", default = "x")
            }
        }
        val shown = withoutOwnSequences(execution.stdout)

        listOf("ja", "nichts", "Pfeile", "(verdeckt)").forEach { text -> shown shouldContain text }
    }

    test("fills every value once and never reads it as a template") {
        problemsOf("--{candidate}") {
            optional("--candidate")
            run {}
        } shouldContainExactly listOf("""error: unknown option "--{candidate}"; did you mean "--candidate"?""")
    }

    test("refuses a placeholder its message does not have") {
        refusalsOf {
            wording { translate(Message.UNKNOWN_OPTION, "{option} {value}") }
            run {}
        } shouldContainExactly listOf(
            """The translation of UNKNOWN_OPTION has the placeholders "value", which the message does not have""",
        )
    }

    test("keeps braces that are no placeholder") {
        ran("--nope") {
            wording { translate(Message.SEE_HELP, "{ {command") }
            run {}
        }.stderr shouldContain "\n{ {command\n"
    }
})
