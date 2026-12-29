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

import com.davils.klix.core.ArgumentFileReader
import com.davils.klix.core.RunScope
import com.davils.klix.core.ValueSource
import com.davils.klix.core.internal.CommandActions
import com.davils.klix.core.internal.CommandTraits
import com.davils.klix.core.internal.InformationSpec
import com.davils.klix.core.internal.OptionRule
import com.davils.klix.core.internal.TreeSettings
import com.davils.klix.core.internal.commandLabel
import com.davils.klix.core.internal.shown
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.validation.ValidationScope

/**
 * What a command declares besides its values, its subcommands and its action: the rules between its options, the
 * sections of its help and, on the root command, the settings of the whole tool.
 *
 * @since 1.1.0
 */
@DavilsDsl
public sealed class CommandDeclarations(
    internal val path: List<String>,
    internal val settings: TreeSettings,
) : ValueDeclarations() {
    /**
     * The text at the end of the help, such as examples; its lines are kept. Empty by default.
     *
     * @since 1.1.0
     */
    public var epilog: String = ""

    internal val problems: MutableList<String> = mutableListOf()
    internal var isHiddenCommand: Boolean = false
    internal var commandDeprecation: String? = null
    private val aliases: MutableMap<String, List<String>> = mutableMapOf()
    private val information: MutableList<InformationSpec> = mutableListOf()
    private val rules: MutableList<OptionRule> = mutableListOf()
    private val validations: MutableList<ValidationScope.() -> Unit> = mutableListOf()
    private var beforeAction: (suspend RunScope.() -> Unit)? = null
    private var isChaining: Boolean = false
    private var isHelpingWhenEmpty: Boolean = false

    /**
     * Leaves the command out of the help of its parent, the suggestions and the completion. It still runs.
     *
     * @since 1.1.0
     */
    public fun hidden() {
        isHiddenCommand = true
    }

    /**
     * Marks the command as deprecated: the help of its parent says so, and klix warns when it runs.
     *
     * @param advice what to use in its place, shown in the warning; empty for none.
     * @since 1.1.0
     */
    public fun deprecated(advice: String = "") {
        commandDeprecation = advice
    }

    /**
     * Declares a section of options in the help, which an option joins with [ValueBuilder.inGroup].
     *
     * @param title the heading of the section.
     * @param description the text below the heading, empty for none.
     * @return the group.
     * @since 1.1.0
     */
    public fun group(title: String, description: String = ""): OptionGroup =
        OptionGroup(title = title, description = description)

    /**
     * Lets at most one of several options be given.
     *
     * An option counts as given when the command line, its environment variable or a source gives it. None of them may
     * be a required option or ask a question.
     *
     * @param options one long name of each option, at least two.
     * @param isRequired whether one of them has to be given.
     * @since 1.1.0
     */
    public fun exclusive(vararg options: String, isRequired: Boolean = false) {
        rules += OptionRule.Exclusive(names = options.toList(), isRequired = isRequired)
    }

    /**
     * Makes an option need others: when [option] is given, each of [others] has to be given too.
     *
     * None of them may ask a question.
     *
     * @param option a long name of the option that needs the others.
     * @param others one long name of each option it needs.
     * @since 1.1.0
     */
    public fun requires(option: String, vararg others: String) {
        rules += OptionRule.Needing(option = option, names = others.toList())
    }

    /**
     * Makes several options stand together: either all of them are given or none.
     *
     * None of them may be a required option or ask a question.
     *
     * @param options one long name of each option, at least two.
     * @since 1.1.0
     */
    public fun together(vararg options: String) {
        rules += OptionRule.Together(options.toList())
    }

    /**
     * Ties options to one value of another option, such as `--bucket` to `--storage s3`.
     *
     * Without that value a tied option may not be given, and a required one is not missing; its value cannot be read
     * then. With that value a required one is required. An option that several calls name belongs to each of their
     * values. A tied option may not ask a question. It counts as given when the command line, its environment
     * variable or a source gives it, so a shared configuration should name only the options of the value it chooses.
     *
     * @param option a long name of the option that decides; it may not be sensitive.
     * @param value the converted value [option] must have.
     * @param options one long name of each option that belongs to the value.
     * @since 1.1.0
     */
    public fun onlyWith(option: String, value: Any, vararg options: String) {
        rules += OptionRule.OnlyWith(option = option, value = value, names = options.toList())
    }

    /**
     * Declares another word for a subcommand, alone or with the first of its arguments:
     * `alias("ci", "commit", "--all")`.
     *
     * klix reads the words in place of the alias. The first of them is a command and never another
     * alias.
     *
     * @param name the other word, in kebab case.
     * @param words the name of a subcommand of this command and the arguments that follow it.
     * @since 1.1.0
     */
    public fun alias(name: String, vararg words: String) {
        val repeated = "Command ${commandLabel(path)} declares the alias ${shown(name)} more than once"
        if (name in aliases) problems += repeated
        aliases[name] = words.toList()
    }

    /**
     * Declares an option that writes a text and ends the tool with success, such as `--license`.
     *
     * Like `--help` it wins over everything after it on the command line.
     *
     * @param names the names of the option, at least one of them long.
     * @param description the description in the help.
     * @param text gives the text. klix escapes its lines and ends them with a line break.
     * @since 1.1.0
     */
    public fun information(vararg names: String, description: String = "", text: () -> String) {
        information += InformationSpec(names = names.toList(), description = description, text = text)
    }

    /**
     * Declares what runs before every subcommand, such as opening what they share.
     *
     * It runs once, after the whole command line was read and checked and before the action of the subcommand, the one
     * of an outer command first. When it fails the subcommand does not run. The own action of the command, which runs
     * without a subcommand, does not have it before it.
     *
     * @param action what runs, in the scope of an action.
     * @since 1.1.0
     */
    public fun before(action: suspend RunScope.() -> Unit) {
        if (beforeAction != null) problems += "Command ${commandLabel(path)} declares before { } more than once"
        beforeAction = action
    }

    /**
     * Checks the values of the command against each other.
     *
     * The rule reads the values as properties. A violation of severity error becomes a problem of the command line, one
     * of severity warning a warning; klix escapes the message and shows it, so it must not contain a sensitive value.
     * It runs after every value is known, those of a prompt included, and before the action.
     *
     * @param rule the rule, such as `if (from > to) fail("--from is after --to")`.
     * @since 1.1.0
     */
    public fun validate(rule: ValidationScope.() -> Unit) {
        validations += rule
    }

    /**
     * Lets one command line run several subcommands in turn: `build clean test`.
     *
     * A word that a subcommand does not take as an argument is the next subcommand. Every subcommand is read and
     * checked before the first one runs, and the first that fails ends the tool. A subcommand can be given once, and
     * none of them has subcommands of its own.
     *
     * @since 1.1.0
     */
    public fun chainsCommands() {
        isChaining = true
    }

    /**
     * Writes the help in place of the problems when the command is given without anything after it.
     *
     * The help goes to the standard error, and the tool ends with `CommandExitCodes.USAGE`.
     *
     * @since 1.1.0
     */
    public fun helpsWhenEmpty() {
        isHelpingWhenEmpty = true
    }

    /**
     * Lets every option of the tool read an environment variable whose name starts with [prefix].
     *
     * `--dry-run` of the command `init` reads `DAVILS_INIT_DRY_RUN` with the prefix `DAVILS`. An option names another
     * variable with [ValueBuilder.fromEnvironment] or has none with [ValueBuilder.noEnvironment]. Only the root command
     * may declare it.
     *
     * @param prefix the first part of the names, in capital letters, digits and underscores.
     * @since 1.1.0
     */
    public fun environmentPrefix(prefix: String): Unit = onRoot("an environment prefix") {
        environmentPrefix = prefix
    }

    /**
     * Reads the names of subcommands and long options without regard to the case of ASCII letters.
     *
     * Short options keep their case, because `-v` and `-V` are two names. Only the root command may declare it.
     *
     * @since 1.1.0
     */
    public fun ignoresCase(): Unit = onRoot("that it ignores case") { isIgnoringCase = true }

    /**
     * Gives the options of the tool values from [source] when neither the command line nor the environment does.
     *
     * Several sources are asked in the order of their declaration. Only the root command may declare one.
     *
     * @param source the source, such as a configuration file.
     * @since 1.1.0
     */
    public fun source(source: ValueSource): Unit = onRoot("a source of values") { sources += source }

    /**
     * Replaces the texts klix writes on its own, such as to speak another language.
     *
     * Only the root command may declare it.
     *
     * @param block the texts.
     * @since 1.1.0
     */
    public fun wording(block: WordingBuilder.() -> Unit): Unit = onRoot("a wording") {
        val builder = WordingBuilder()
        builder.block()
        problems += builder.problems
        wording = builder.build()
    }

    /**
     * Reads `@path` on the command line as the arguments in that file.
     *
     * The file holds arguments separated by spaces and line breaks. Quotation marks, single or double, keep a text
     * together, a backslash outside single ones takes the next character as it is, and `#` at the start of a word
     * begins a comment. The arguments of a file are not read as argument files again. `@@name` is the argument `@name`,
     * and after `--` nothing is a file. The value of an option is never one either: `--token @text` is that text.
     *
     * Whoever writes the command line chooses the file, so a tool that runs with more rights than its caller must not
     * declare it. Only the root command may.
     *
     * @param reader reads the files.
     * @since 1.1.0
     */
    public fun argumentFiles(reader: ArgumentFileReader): Unit = onRoot("argument files") {
        argumentFileReader = reader
    }

    /**
     * Adds `--generate-completion <shell>`, which writes a completion script for Bash, Zsh or Fish.
     *
     * The script holds nothing but the name of the tool. When the user completes a command line, it starts the tool
     * with the hidden first word `__complete`; the tool answers with candidates and runs no action. Only the root
     * command may declare it.
     *
     * @since 1.1.0
     */
    public fun completion(): Unit = onRoot("a completion") { isCompleting = true }

    internal fun traits(): CommandTraits = CommandTraits(
        aliases = aliases.toMap(),
        information = information.toList(),
        rules = rules.toList(),
        isChaining = isChaining,
        isHelpingWhenEmpty = isHelpingWhenEmpty,
    )

    internal fun actions(action: (suspend RunScope.() -> Unit)?): CommandActions =
        CommandActions(before = beforeAction, action = action, validations = validations.toList())

    private fun onRoot(subject: String, setting: TreeSettings.() -> Unit) {
        val misplaced = "Command ${commandLabel(path)} declares $subject, which only the root command may"
        if (path.size > 1) problems += misplaced
        settings.setting()
    }
}
