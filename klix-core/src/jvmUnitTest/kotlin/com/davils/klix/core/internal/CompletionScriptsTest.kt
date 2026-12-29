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
package com.davils.klix.core.internal

import com.davils.klix.core.Shell
import com.davils.klix.core.fixture.hasProgram
import com.davils.klix.core.fixture.programOutput
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import java.io.File

private const val TOOL: String = "tool"
private const val BASH: String = "bash"
private const val NONE: String = "none"
private const val DEMO: String = "demo"
private const val SPACED: String = "two words"
private const val HOSTILE: String = "a$(touch pwned)`touch pwned`;touch pwned"

private val harness: String = $$"""
    |command() { printf '%s\n' "$*" > asked; printf '%s\n' "$answer"; }
    |answer=$2
    |eval "$1"
    |COMP_LINE=$3
    |COMP_POINT=${#COMP_LINE}
    |COMP_WORDS=("${@:4}")
    |COMP_CWORD=$((${#COMP_WORDS[@]} - 1))
    |last=${COMP_WORDS[COMP_CWORD]}
    |quote=''
    |if [[ $last == [\"\']* ]]; then quote=${last:0:1}; fi
    |_tool_complete
    |for one in "${COMPREPLY[@]}"; do eval "printf '%s\n' $quote$one$quote"; done
    |if [[ -e pwned ]]; then echo "a candidate was executed"; fi
""".trimMargin()

private suspend fun File.completed(line: String, vararg words: String, answer: List<String>): List<String> {
    val script = completionScript(name = TOOL, shell = Shell.BASH)
    val lines = answer.joinToString(separator = "\n")
    val shown = programOutput(BASH, "-c", harness, BASH, script, lines, line, *words, folder = this)
    return shown.lines().filter { candidate -> candidate.isNotEmpty() }
}

private const val ASKED: String = "asked"
private const val FILES: String = "files"
private const val DIRECTORIES: String = "directories"
private const val PWNED: String = "pwned"
private const val EXECUTING: String = "\${x:-\$(touch $PWNED)}"

class CompletionScriptsTest : FunSpec({
    context("the script of Bash").config(enabled = hasProgram(BASH)) {
        test("asks the tool with every word up to the cursor") {
            val folder = tempdir()

            val offered = folder.completed("tool init --a", TOOL, "init", "--a", answer = listOf(NONE, "--all\tAll"))

            offered shouldContainExactly listOf("--all")
            folder.resolve(ASKED).readText() shouldBe "tool __complete init --a\n"
        }

        test("keeps a word that Bash splits at an equals sign in one piece") {
            val folder = tempdir()

            val answer = listOf(NONE, "--size=large")
            val offered = folder.completed("tool --size=l", TOOL, "--size", "=", "l", answer = answer)

            offered shouldContainExactly listOf("large")
            folder.resolve(ASKED).readText() shouldBe "tool __complete --size=l\n"
        }

        test("quotes a candidate, so the shell never reads it as code") {
            val folder = tempdir()

            val offered = folder.completed("tool ", TOOL, "", answer = listOf(NONE, HOSTILE, SPACED, "it's"))

            offered shouldContainExactly listOf(HOSTILE, SPACED, "it's")
        }

        listOf("\"", "'").forEach { quote ->
            test("leaves out what the open quote $quote cannot hold") {
                val folder = tempdir()

                val answer = listOf(NONE, HOSTILE, SPACED, "it's")
                val offered = folder.completed("tool $quote", TOOL, quote, answer = answer)

                offered shouldContainExactly listOf(SPACED)
            }
        }

        test("never executes what is typed") {
            val folder = tempdir()

            folder.completed("tool $HOSTILE", TOOL, HOSTILE, answer = listOf(NONE)) shouldBe emptyList()
        }

        test("offers the files of the folder") {
            val folder = tempdir()
            val names = listOf("b file.txt", "b$HOSTILE")
            names.forEach { name -> folder.resolve(name).createNewFile() }

            folder.completed("tool b", TOOL, "b", answer = listOf(FILES)) shouldContainExactlyInAnyOrder names
        }

        test("offers nothing when the tool does not answer") {
            val folder = tempdir()

            folder.completed("tool ", TOOL, "", answer = emptyList()) shouldBe emptyList()
        }
    }

    Shell.entries.forEach { shell ->
        test("the script of ${shell.label} is well-formed").config(enabled = hasProgram(shell.label)) {
            val folder = tempdir()
            folder.resolve(DEMO).writeText(completionScript(name = TOOL, shell = shell))

            programOutput(BASH, "-c", "${shell.label} -n $DEMO 2>&1", folder = folder) shouldBe ""
        }
    }

    context("the words of Bash").config(enabled = hasProgram(BASH)) {
        test("are split at an at sign and still completed as one") {
            val folder = tempdir()

            val offered = folder.completed("tool a@b", TOOL, "a", "@", "b", answer = listOf(NONE, "a@bz"))

            offered shouldContainExactly listOf("bz")
            folder.resolve(ASKED).readText() shouldBe "tool __complete a@b\n"
        }

        test("keep what stands before a colon inside a quotation") {
            val folder = tempdir()

            val offered = folder.completed("tool \"a:b", TOOL, "\"a:b", answer = listOf(NONE, "a:bz"))

            offered shouldContainExactly listOf("a:bz")
        }

        test("reach the tool without their quoting") {
            val folder = tempdir()

            folder.completed("tool 'x y' a\\ \"b", TOOL, "'x y'", "a\\ \"b", answer = listOf(NONE))

            folder.resolve(ASKED).readText() shouldBe "tool __complete x y a b\n"
        }

        test("offer a file with a colon without what Bash keeps") {
            val folder = tempdir()
            folder.resolve("a:b.txt").createNewFile()
            val words = arrayOf(TOOL, "--output", "=", "a", ":", "b")

            folder.completed("tool --output=a:b", words = words, answer = listOf(FILES)) shouldContainExactly
                listOf("b.txt")
        }
    }

    context("a hostile folder").config(enabled = hasProgram(BASH)) {
        val names = listOf("x'", "x\"", "x\\b", "x").map { start -> start + EXECUTING }

        names.forEach { name ->
            test("named $name is offered and never executed") {
                val folder = tempdir()
                folder.resolve(name).mkdir()

                listOf(FILES, DIRECTORIES).forEach { directive ->
                    folder.completed("tool x", TOOL, "x", answer = listOf(directive)) shouldContainExactly listOf(name)
                }
                folder.resolve(PWNED).exists() shouldBe false
            }

            test("named $name is not executed as the start of a path") {
                val folder = tempdir()
                val quoted = "'" + name.replace(oldValue = "'", newValue = "'\\''") + "/new"
                val escaped = name.map { letter -> "\\$letter" }.joinToString("") + "/new/"

                listOf(quoted, escaped, "$name/new").forEach { word ->
                    folder.completed("tool $word", TOOL, word, answer = listOf(FILES)) shouldBe emptyList()
                }
                folder.resolve(PWNED).exists() shouldBe false
            }
        }

        test("does not reach the names of hosts and users") {
            val folder = tempdir()
            val word = "'$EXECUTING/"

            listOf("hosts", "users").forEach { directive ->
                folder.completed("tool $word", TOOL, word, answer = listOf(directive)) shouldBe emptyList()
            }
            folder.resolve(PWNED).exists() shouldBe false
        }
    }

    test("a closed quotation keeps what stands before it").config(enabled = hasProgram(BASH)) {
        val folder = tempdir()

        folder.completed("tool \"a\"b", TOOL, "\"a\"b", answer = listOf(NONE, "abc")) shouldContainExactly
            listOf("abc")
        folder.resolve(ASKED).readText() shouldBe "tool __complete ab\n"
    }

    test("only folders are offered where a folder is wanted").config(enabled = hasProgram(BASH)) {
        val folder = tempdir()
        folder.resolve("a.txt").createNewFile()
        folder.resolve("ab").mkdir()

        folder.completed("tool a", TOOL, "a", answer = listOf(DIRECTORIES)) shouldContainExactly listOf("ab")
    }
})
