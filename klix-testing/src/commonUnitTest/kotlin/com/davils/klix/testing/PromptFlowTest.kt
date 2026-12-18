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
@file:OptIn(DavilsInternal::class)

package com.davils.klix.testing

import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.cli
import com.davils.klix.core.declaration.CommandBuilder
import com.davils.knot.shutdown.exit.ExitCode
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val TOOL: String = "tool"
private const val PROJECT_NAME: String = "Project name"
private const val TEMPLATE: String = "Template"
private const val DEMO: String = "demo"
private const val SECRET: String = "hunter2"
private const val NAME_SUMMARY: String = "✔ Project name · demo"
private const val TEMPLATE_SUMMARY: String = "✔ Template · service"

private val templates: List<String> = listOf("library", "service")

private suspend fun ScriptedTerminal.executed(declaration: CommandBuilder.() -> Unit): ExitCode =
    cli(TOOL, declaration).execute(argv = emptyList(), environment = emptyMap(), terminal = this)

class PromptFlowTest : FunSpec({
    test("shows the summary of every answer") {
        val terminal = ScriptedTerminal(DEMO, Keys.ENTER, Keys.DOWN, Keys.ENTER)

        terminal.executed {
            run {
                ask(PROJECT_NAME, default = null)
                select(TEMPLATE, templates, default = templates.first())
            }
        }

        terminal.screen shouldBe listOf(NAME_SUMMARY, TEMPLATE_SUMMARY)
    }

    test("shows what the tool writes after the prompts") {
        val terminal = ScriptedTerminal(DEMO, Keys.ENTER, Keys.DOWN, Keys.ENTER)

        val exitCode = terminal.executed {
            run {
                val name = ask(PROJECT_NAME, default = null)
                val template = select(TEMPLATE, templates, default = templates.first())
                success("Created $name from $template")
            }
        }

        exitCode shouldBe CommandExitCodes.SUCCESS
        terminal.screen shouldBe listOf(NAME_SUMMARY, TEMPLATE_SUMMARY, "✔ Created demo from service")
    }

    test("asks for a declared value that is missing") {
        val terminal = ScriptedTerminal(DEMO, Keys.ENTER)
        val names = mutableListOf<String>()

        val exitCode = terminal.executed {
            val name by argument("name") { prompt(PROJECT_NAME) }
            run { names += name }
        }

        exitCode shouldBe CommandExitCodes.SUCCESS
        names shouldBe listOf(DEMO)
        terminal.screen shouldBe listOf(NAME_SUMMARY)
    }

    test("restores the cursor after Ctrl+C") {
        val terminal = ScriptedTerminal(Keys.DOWN, Keys.CTRL_C)

        val exitCode = terminal.executed { run { select(TEMPLATE, templates, default = null) } }

        exitCode shouldBe CommandExitCodes.CANCELLED
        terminal.isCursorVisible shouldBe true
        terminal.screen shouldBe listOf("✖ Template", "error: cancelled")
    }

    test("never shows a secret") {
        val terminal = ScriptedTerminal(SECRET, Keys.BACKSPACE, "2", Keys.ENTER)

        terminal.executed { run { secret("Token", default = null) } }

        terminal.screen.any { line -> line.contains(SECRET) } shouldBe false
        terminal.output.contains(SECRET) shouldBe false
        terminal.screen shouldBe listOf("✔ Token · ${SafeText.REDACTED}")
    }
})
