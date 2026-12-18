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
import com.davils.klix.core.cli
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import com.davils.kore.core.Limits as KoreLimits

private const val TOOL: String = "tool"
private const val INIT: String = "init"
private const val WORD: String = "word"
private const val VERBOSE: String = "--verbose"
private const val VERSION: String = "1.0.0"
private const val TOKEN_OPTION: String = "--token"
private const val BAD_NAME: String = "Bad_Name"
private const val HELP: String = "--help"
private const val VERSION_OPTION: String = "--version"
private const val TOKEN_VARIABLE: String = "TOKEN"
private const val TAG_OPTION: String = "--tag"
private const val MULTIPLE_PROMPT_REFUSAL: String =
    """- Command "tool" lets "--tag" prompt, which a multiple value may only with choices and when not sensitive"""

private fun refusalOf(block: CommandBuilder.() -> Unit): String =
    shouldThrow<IllegalArgumentException> { cli(TOOL, block) }.message.orEmpty()

class DeclarationTest : FunSpec({
    context("a sound declaration") {
        test("is accepted") {
            shouldNotThrowAny {
                cli("davils") {
                    description = "Creates new Davils projects"
                    version = VERSION
                    command(INIT) {
                        argument("name") { describedAs("Directory of the new project") }
                        defaulted(
                            "--template",
                            "-t",
                            default = "library",
                            type = Converters.choice("library", "service"),
                        )
                        multiple("--feature")
                        optional(TOKEN_OPTION) {
                            sensitive()
                            fromEnvironment("DAVILS_TOKEN")
                        }
                        flag("--yes", "-y")
                        run {}
                    }
                }
            }
        }
    }

    context("every kind of value") {
        test("can be declared with and without a converter") {
            shouldNotThrowAny {
                cli(TOOL) {
                    command(INIT) {
                        argument("count", type = Converters.int)
                        optionalArgument("rest", type = Converters.int)
                        required("--name")
                        required("--port", type = Converters.int)
                        defaulted("--host", default = "localhost")
                        optional("--label")
                        optional("--retries", type = Converters.int)
                        multiple("--tag")
                        multiple("--size", type = Converters.int)
                        flag("--dry-run", "-n")
                        run {}
                    }
                }
            }
        }

        test("a cli names its program") {
            cli(TOOL) { run {} }.toString() shouldContain TOOL
        }
    }

    context("names") {
        test("a command name that is not kebab case is refused") {
            refusalOf { command(BAD_NAME) { run {} } } shouldContain BAD_NAME
        }

        test("a program name that is not kebab case is refused") {
            shouldThrow<IllegalArgumentException> {
                cli(
                    "My Tool",
                ) { run {} }
            }.message.orEmpty() shouldContain "My Tool"
        }

        test("an option name without dashes is refused") {
            refusalOf {
                flag("verbose")
                run {}
            } shouldContain "verbose"
        }

        test("a short name of more than one character is refused") {
            refusalOf {
                flag(VERBOSE, "-vv")
                run {}
            } shouldContain "-vv"
        }

        test("a name of two characters without a dash is refused") {
            refusalOf {
                flag(VERBOSE, "vv")
                run {}
            } shouldContain "\"vv\""
        }

        test("a short name of a sign instead of a letter or digit is refused") {
            refusalOf {
                flag(VERBOSE, "-?")
                run {}
            } shouldContain "-?"
        }

        test("a short name of a digit is accepted") {
            shouldNotThrowAny {
                cli(TOOL) {
                    flag("--first", "-1")
                    run {}
                }
            }
        }

        test("an argument declared twice is refused") {
            refusalOf {
                argument(WORD)
                argument(WORD)
                run {}
            } shouldContain WORD
        }

        test("an option with no long name is refused") {
            refusalOf {
                flag("-v")
                run {}
            } shouldContain "-v"
        }

        test("an option with no name at all is refused") {
            refusalOf {
                flag()
                run {}
            } shouldContain "no name"
        }

        test("an argument name that is not kebab case is refused") {
            refusalOf {
                argument("Word Two")
                run {}
            } shouldContain "Word Two"
        }

        test("a name declared twice in one command is refused") {
            refusalOf {
                flag(VERBOSE)
                optional(VERBOSE)
                run {}
            } shouldContain VERBOSE
        }

        test("a command declared twice is refused") {
            refusalOf {
                command(INIT) { run {} }
                command(INIT) { run {} }
            } shouldContain INIT
        }

        test("the same name may be declared on two different commands") {
            shouldNotThrowAny {
                cli(TOOL) {
                    command(INIT) {
                        flag(VERBOSE)
                        run {}
                    }
                    command("build") {
                        flag(VERBOSE)
                        run {}
                    }
                }
            }
        }
    }

    context("reserved names") {
        test("help is reserved on every command") {
            refusalOf {
                command(INIT) {
                    flag(HELP)
                    run {}
                }
            } shouldContain HELP
            refusalOf {
                command(INIT) {
                    flag("--hint", "-h")
                    run {}
                }
            } shouldContain "-h"
        }

        test("version is reserved on the root when it has a version") {
            refusalOf {
                version = VERSION
                flag(VERSION_OPTION)
                run {}
            } shouldContain VERSION_OPTION
        }

        test("version is free on the root without a version") {
            shouldNotThrowAny {
                cli(TOOL) {
                    flag(VERSION_OPTION)
                    run {}
                }
            }
        }
    }

    context("the shape of a command") {
        test("a command with subcommands and arguments is refused") {
            refusalOf {
                argument(WORD)
                command(INIT) { run {} }
            } shouldContain WORD
        }

        test("a required argument after an optional one is refused") {
            refusalOf {
                optionalArgument("first", type = Converters.int)
                argument("second")
                run {}
            } shouldContain "second"
        }

        test("a command without subcommands needs an action") {
            refusalOf { command(INIT) {} } shouldContain INIT
        }

        test("a command with subcommands needs no action") {
            shouldNotThrowAny { cli(TOOL) { command(INIT) { run {} } } }
        }

        test("an action is set at most once") {
            refusalOf {
                run {}
                run {}
            } shouldContain "action"
        }

        test("a version below the root is refused") {
            refusalOf {
                command(INIT) {
                    version = VERSION
                    run {}
                }
            } shouldContain "version"
        }
    }

    context("skipping prompts") {
        test("a flag may skip prompts") {
            shouldNotThrowAny {
                cli(TOOL) {
                    flag("--yes", "-y") { skipsPrompts() }
                    run {}
                }
            }
        }

        test("an option that skips prompts is refused") {
            val lines = refusalOf {
                optional("--x") { skipsPrompts() }
                run {}
            }.lines()

            lines.contains("""- Command "tool" declares "--x" as skipping prompts, which only a flag may""") shouldBe
                true
        }

        test("an argument that skips prompts is refused") {
            val lines = refusalOf {
                argument(WORD) { skipsPrompts() }
                run {}
            }.lines()

            lines.contains("""- Command "tool" declares "<word>" as skipping prompts, which only a flag may""") shouldBe
                true
        }
    }

    context("questions") {
        test("every kind of value may ask") {
            shouldNotThrowAny {
                cli(TOOL) {
                    argument(WORD) { prompt("Word") }
                    required("--name") { prompt("Name") }
                    defaulted("--host", default = "localhost") { prompt("Host") }
                    optional(TOKEN_OPTION) {
                        sensitive()
                        prompt("Token")
                    }
                    multiple("--size", type = Converters.choice("s", "m")) { prompt("Sizes") }
                    flag("--force") { prompt("Overwrite?") }
                    run {}
                }
            }
        }

        test("a multiple value without choices is refused") {
            val lines = refusalOf {
                multiple(TAG_OPTION) { prompt("Tags") }
                run {}
            }.lines()

            lines.contains(MULTIPLE_PROMPT_REFUSAL) shouldBe true
        }

        test("a sensitive multiple value is refused") {
            val lines = refusalOf {
                multiple(TAG_OPTION, type = Converters.choice("a", "b")) {
                    sensitive()
                    prompt("Tags")
                }
                run {}
            }.lines()

            lines.contains(MULTIPLE_PROMPT_REFUSAL) shouldBe true
        }

        test("a blank question is refused") {
            val lines = refusalOf {
                optional("--x") { prompt(" ") }
                run {}
            }.lines()

            lines.contains("""- Command "tool" declares an empty question for "--x"""") shouldBe true
        }

        test("a flag that skips prompts and asks is refused") {
            val lines = refusalOf {
                flag("--skip") {
                    skipsPrompts()
                    prompt("Skip every question?")
                }
                run {}
            }.lines()

            lines.contains("""- Command "tool" declares a question for "--skip", which skips prompts""") shouldBe true
        }
    }

    context("environment variables") {
        test("an argument cannot read the environment") {
            refusalOf {
                argument(WORD) { fromEnvironment("WORD") }
                run {}
            } shouldContain WORD
        }

        test("a variable name that is not well formed is refused") {
            refusalOf {
                optional(TOKEN_OPTION) { fromEnvironment("1TOKEN") }
                run {}
            } shouldContain "1TOKEN"
        }

        test("a variable of letters, digits and underscores in any case is accepted") {
            shouldNotThrowAny {
                cli(TOOL) {
                    optional("--token") { fromEnvironment("my_Token_2") }
                    run {}
                }
            }
        }

        test("a variable with a dash, an empty one and an overlong one are refused") {
            val overlong = "A".repeat(KoreLimits.MAX_NAME_LENGTH + 1)
            val message = refusalOf {
                optional("--first") { fromEnvironment("MY-TOKEN") }
                optional("--second") { fromEnvironment("") }
                optional("--third") { fromEnvironment(overlong) }
                run {}
            }

            message shouldContain "MY-TOKEN"
            message shouldContain "\"\""
            message shouldContain "AAAA"
        }

        test("two options of one command cannot read the same variable") {
            refusalOf {
                optional(TOKEN_OPTION) { fromEnvironment(TOKEN_VARIABLE) }
                optional("--secret") { fromEnvironment(TOKEN_VARIABLE) }
                run {}
            } shouldContain TOKEN_VARIABLE
        }
    }

    context("limits") {
        test("a tree deeper than the most levels is refused") {
            refusalOf { nested(Limits.MAX_COMMAND_DEPTH + 1) } shouldContain "deep"
        }

        test("a tree exactly as deep as the most levels is accepted") {
            shouldNotThrowAny { cli(TOOL) { nested(Limits.MAX_COMMAND_DEPTH) } }
        }

        test("as many declarations as allowed in one command are accepted") {
            shouldNotThrowAny {
                cli(TOOL) {
                    repeat(Limits.MAX_DECLARATIONS) { index -> flag("--flag-$index") }
                    run {}
                }
            }
        }

        test("more declarations than allowed in one command are refused") {
            refusalOf {
                repeat(Limits.MAX_DECLARATIONS + 1) { index -> flag("--flag-$index") }
                run {}
            } shouldContain "${Limits.MAX_DECLARATIONS}"
        }
    }

    context("the refusal") {
        test("lists every broken rule at once") {
            val message = refusalOf {
                command(BAD_NAME) { run {} }
                command(INIT) { flag(HELP) }
            }

            message shouldContain BAD_NAME
            message shouldContain HELP
            message shouldContain "\"tool init\""
        }

        test("escapes a hostile name on every line") {
            val hostile = "init${HostileFragments.RIGHT_TO_LEFT_OVERRIDE}${HostileFragments.CLEAR_SCREEN}\nforged"

            val lines = refusalOf { command(hostile) { run {} } }.lines()

            lines.all { line -> isSafeToShow(line) } shouldBe true
            lines.none { line -> line.startsWith("forged") } shouldBe true
        }
    }

    context("a value") {
        test("cannot be read before a command line was read") {
            val handles = mutableListOf<ValueHandle<String>>()
            cli(TOOL) {
                handles += argument(WORD)
                run {}
            }
            val word by handles.single()

            shouldThrow<IllegalStateException> { word.length }.message.orEmpty() shouldContain WORD
        }

        test("is given once per execution and never replaced") {
            val handle = ValueHandle<String>("<word>")
            handle.bind(WORD)

            shouldThrow<IllegalStateException> { handle.bind(VERBOSE) }.message.orEmpty() shouldContain "bound twice"
        }
    }
})

private fun CommandBuilder.nested(levels: Int) {
    if (levels == 0) {
        run {}
        return
    }
    command("level-$levels") { nested(levels - 1) }
}
