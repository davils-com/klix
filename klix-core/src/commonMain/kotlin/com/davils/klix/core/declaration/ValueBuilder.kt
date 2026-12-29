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
import com.davils.klix.core.Suggested
import com.davils.klix.core.internal.Suggesting
import com.davils.klix.core.internal.ValueCheck
import com.davils.klix.core.internal.ValueDetails
import com.davils.klix.core.internal.ValueOrigins
import com.davils.klix.core.internal.ValuePresentation
import com.davils.klix.core.internal.ValueQuestion
import com.davils.klix.core.internal.ValueRules
import com.davils.klix.core.internal.Wording
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.validation.ValidationScope

/**
 * Describes one argument, option or flag while it is declared in a [CommandBuilder].
 *
 * @param T the type of the value.
 * @since 1.0.0
 */
@DavilsDsl
public class ValueBuilder<T> internal constructor() {
    private var description: String = ""
    private var environmentVariable: String? = null
    private var isSensitive: Boolean = false
    private var isSkippingPrompts: Boolean = false
    private var question: String? = null
    private var repeatedQuestion: String? = null
    private var isEnvironmentRefused: Boolean = false
    private var isNegatable: Boolean = false
    private var isHidden: Boolean = false
    private var isTakingUnknown: Boolean = false
    private var deprecation: String? = null
    private var delimiter: String? = null
    private var placeholder: String? = null
    private var optionGroup: OptionGroup? = null
    private var implied: T? = null
    private var suggested: Suggested? = null
    private var suggesting: (suspend (String) -> List<String>)? = null
    private val rules: MutableList<ValidationScope.(T) -> Unit> = mutableListOf()
    private val checks: MutableList<ValueCheck<T>> = mutableListOf()

    /**
     * Sets the text that the help shows next to the value; it is escaped wherever it is shown.
     *
     * @param text the description, a single line.
     * @since 1.0.0
     */
    public fun describedAs(text: String) {
        description = text
    }

    /**
     * Reads the value from the environment variable [variable] when the command line does not give it.
     *
     * The command line always wins. Only options and flags read the environment; an argument that declares a
     * variable is refused when the commands are declared, as is a variable that is not well formed, such as one that
     * starts with a digit, or one that two values of the same command read.
     *
     * @param variable the name of the variable, such as `DAVILS_TOKEN`.
     * @since 1.0.0
     */
    public fun fromEnvironment(variable: String) {
        environmentVariable = variable
    }

    /**
     * Marks the value as sensitive, such as a password or a token.
     *
     * A sensitive value never appears in a message, an error, the help or a `toString`; it is replaced by a mask that
     * reveals neither its length nor its content. Given on the command line while it can also come from the
     * environment, it raises a warning, because other users of the machine can see a command line.
     *
     * @since 1.0.0
     */
    public fun sensitive() {
        isSensitive = true
    }

    /**
     * Makes the flag skip every prompt of its command and of the commands below it, such as `--yes`.
     *
     * When the flag is `true`, from the command line or from its environment variable, `ask`, `secret`, `confirm`,
     * `select` and `multiSelect` of [com.davils.klix.core.RunScope] take their non-interactive answer without
     * asking, as on a terminal that is not interactive, and a value declared with [prompt] falls back as if it had no
     * question. Only a flag may skip prompts; an argument or an option that declares it is refused when the commands
     * are declared, as is a flag that skips prompts and declares a question itself.
     *
     * @since 1.1.0
     */
    public fun skipsPrompts() {
        isSkippingPrompts = true
    }

    /**
     * Asks [question] for the value when neither the command line nor its environment variable gives it.
     *
     * klix asks only where the prompts of [com.davils.klix.core.RunScope] ask: when the terminal is interactive, has
     * cursor control and reads input, and no flag declared with [skipsPrompts], such as `--yes`, is `true`. Otherwise
     * the value falls back as if it had no question: it takes its default, or is reported missing when it is
     * required. Every question is asked after the command line was read and found sound, before the action runs, in
     * the order of the declarations and those of a parent command first. Ctrl+C or the end of the input ends the
     * command with [com.davils.klix.core.CommandExitCodes.CANCELLED], 130.
     *
     * The kind of prompt follows from the value, the first match wins:
     *
     * | Value | Prompt |
     * |---|---|
     * | a flag | yes or no, `no` by default |
     * | `multiple` with a choice converter, not sensitive | a selection of several choices, none marked |
     * | `sensitive()` | a secret, never shown |
     * | a choice converter, such as `Converters.choice` | a selection, the cursor on the default; see below |
     * | anything else | text, which the converter reads |
     *
     * Typed text is read by the converter of the value as text from the command line is; a refused answer shows the
     * reason of its `ConversionException`, or `could not be read as <type>` for any other failure and for every
     * failure of a sensitive value, and the user types again. An empty answer takes the default of `defaulted`, leaves
     * `optional` and `optionalArgument` out and is refused with `enter a value` otherwise. Only an empty answer takes
     * the default; typed text, even the text of the default, is read by the converter. The prompt shows the default
     * unless the value is sensitive. The selection of an `optional` or `optionalArgument` value ends with the entry
     * `(none)`, which leaves the value out; such a value has no default, so the cursor starts on `(none)`, and Enter
     * gives what the value is where nobody can answer.
     *
     * The question is escaped before it is shown. A blank question, a question on a flag that skips prompts and a
     * question on a `multiple` value without a choice converter or that is sensitive are refused when the commands
     * are declared.
     *
     * @param question the question, a single line, such as `Project name`.
     * @since 1.1.0
     */
    public fun prompt(question: String) {
        this.question = question
    }

    /**
     * Asks [question] for the value like `prompt(question)` and then [repeated], until both answers are the same.
     *
     * It is meant for a new password. Only a value that is typed can be repeated, not one that is chosen.
     *
     * @param question the question of the first prompt.
     * @param repeated the question of the second prompt.
     * @since 1.1.0
     */
    public fun prompt(question: String, repeated: String) {
        this.question = question
        repeatedQuestion = repeated
    }

    /**
     * Lets no environment variable give the value, although the root command declares an `environmentPrefix`.
     *
     * @since 1.1.0
     */
    public fun noEnvironment() {
        isEnvironmentRefused = true
    }

    /**
     * Gives a flag a second name that turns it off: `--no-color` for `--color`.
     *
     * Only a flag may be negatable. Both names on one command line are a problem.
     *
     * @since 1.1.0
     */
    public fun negatable() {
        isNegatable = true
    }

    /**
     * Reads several values from one text, separated by [delimiter], such as `--tag a,b`.
     *
     * It applies to the command line, the environment variable and the sources alike, and only to an option or an
     * argument with any number of values.
     *
     * @param delimiter the text between two values, not empty.
     * @since 1.1.0
     */
    public fun split(delimiter: String) {
        this.delimiter = delimiter
    }

    /**
     * Lets the option stand without a value, which then is [value]: `--color` next to `--color=never`.
     *
     * A value has to be attached with an equals sign, or to the letter of a short name; the next argument is never
     * taken. Only an option with one value may have an implied one.
     *
     * @param value the value of the option without one.
     * @since 1.1.0
     */
    public fun impliedValue(value: T) {
        implied = value
    }

    /**
     * Names the value in the help, in place of the name of its type, such as `<port>` for `--listen <port>`.
     *
     * @param text the name, without the angle brackets.
     * @since 1.1.0
     */
    public fun placeholder(text: String) {
        placeholder = text
    }

    /**
     * Lists the option in the section of [group] in the help. Only an option may be in a group.
     *
     * @param group the group, declared with [CommandDeclarations.group].
     * @since 1.1.0
     */
    public fun inGroup(group: OptionGroup) {
        optionGroup = group
    }

    /**
     * Leaves the value out of the help, the suggestions and the completion. It is still read.
     *
     * @since 1.1.0
     */
    public fun hidden() {
        isHidden = true
    }

    /**
     * Marks the option as deprecated: the help says so, and klix warns when it is given.
     *
     * @param advice what to use in its place, shown in the warning; empty for none.
     * @since 1.1.0
     */
    public fun deprecated(advice: String = "") {
        deprecation = advice
    }

    /**
     * Lets an argument with any number of values take the options the command does not declare, in their order.
     *
     * It is meant for a tool that passes its command line on to another one. Without it an unknown option is a problem.
     *
     * @since 1.1.0
     */
    public fun takesUnknownOptions() {
        isTakingUnknown = true
    }

    /**
     * Checks every value that is given with a rule of Kore.
     *
     * A violation of severity error becomes a problem of the command line, one of severity warning a warning. The rule
     * sees given, sourced and prompted values, not a default. The message of a violation of a `sensitive()` value is
     * not shown. A rule that throws refuses the value.
     *
     * @param rule the rule, called with the value.
     * @since 1.1.0
     */
    public fun validate(rule: ValidationScope.(T) -> Unit) {
        rules += rule
    }

    /**
     * Checks every value that is given with a condition that may suspend, such as a look at the disk.
     *
     * The conditions run after every rule of [validate] passed. One that throws refuses the value.
     *
     * @param problem what is wrong with a value that does not meet the condition, such as `does not exist`.
     * @param isMet the condition, called with the value.
     * @since 1.1.0
     */
    public fun check(problem: String, isMet: suspend (T) -> Boolean) {
        checks += ValueCheck(problem = problem, isMet = isMet)
    }

    /**
     * Lets the shell itself suggest values when it completes a command line.
     *
     * Values of a choice are suggested without it.
     *
     * @param suggested what the shell suggests.
     * @since 1.1.0
     */
    public fun suggests(suggested: Suggested) {
        this.suggested = suggested
    }

    /**
     * Suggests values when a shell completes a command line.
     *
     * klix calls [candidates] in the process the completion script starts, and runs no action in it. It shows the
     * candidates that start with the text typed so far, at most [Limits.MAX_SUGGESTIONS], and leaves out a candidate
     * with a control character. A failure suggests nothing. A `sensitive()` value is never suggested.
     *
     * @param candidates the values, called with the untrusted text typed so far.
     * @since 1.1.0
     */
    public fun suggests(candidates: suspend (typed: String) -> List<String>) {
        suggesting = candidates
    }

    internal fun impliedValue(): T? = implied

    internal fun rules(collective: (List<T>, Wording) -> String?): ValueRules<T> =
        ValueRules(rules = rules.toList(), checks = checks.toList(), collective = collective)

    internal fun details(): ValueDetails = ValueDetails(
        presentation = ValuePresentation(
            description = description,
            placeholder = placeholder,
            group = optionGroup,
            isHidden = isHidden,
            deprecation = deprecation,
        ),
        origins = ValueOrigins(
            variable = environmentVariable,
            isEnvironmentRefused = isEnvironmentRefused,
            delimiter = delimiter,
            isNegatable = isNegatable,
            isTakingUnknown = isTakingUnknown,
        ),
        asking = question?.let { text -> ValueQuestion(text = text, repeated = repeatedQuestion) },
        suggesting = Suggesting(shell = suggested, tool = suggesting),
        isSensitive = isSensitive,
        isSkippingPrompts = isSkippingPrompts,
    )
}
