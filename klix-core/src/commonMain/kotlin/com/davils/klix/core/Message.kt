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

/**
 * A text klix writes on its own: the headings and marks of a help, the problems of a command line and the hints of a
 * prompt.
 *
 * A tool replaces them with `wording { }` on its root command, to speak another language. [text] is the English one. A
 * word in braces is a placeholder; klix fills it with a value that is escaped and, where it comes from the command
 * line, in quotation marks. A value is filled in once and never read as a template again.
 *
 * @property text the English text with its placeholders.
 * @since 1.1.0
 */
public enum class Message(public val text: String) {
    /**
     * The word before the usage line of a help.
     *
     * @since 1.1.0
     */
    USAGE("Usage"),

    /**
     * The heading of the subcommands in a help.
     *
     * @since 1.1.0
     */
    COMMANDS("Commands"),

    /**
     * The heading of the arguments in a help.
     *
     * @since 1.1.0
     */
    ARGUMENTS("Arguments"),

    /**
     * The heading of the options without a group in a help.
     *
     * @since 1.1.0
     */
    OPTIONS("Options"),

    /**
     * The place of the options in the usage line.
     *
     * @since 1.1.0
     */
    OPTIONS_PLACEHOLDER("[options]"),

    /**
     * The place of a subcommand in the usage line.
     *
     * @since 1.1.0
     */
    COMMAND_PLACEHOLDER("<command>"),

    /**
     * The description of `--help`.
     *
     * @since 1.1.0
     */
    HELP_DESCRIPTION("Show this help and exit"),

    /**
     * The description of `--version`.
     *
     * @since 1.1.0
     */
    VERSION_DESCRIPTION("Show the version and exit"),

    /**
     * The description of `--generate-completion`.
     *
     * @since 1.1.0
     */
    COMPLETION_DESCRIPTION("Write the completion script of a shell and exit"),

    /**
     * The description of an alias in a help. Placeholders: `{command}`.
     *
     * @since 1.1.0
     */
    ALIAS_DESCRIPTION("Same as {command}"),

    /**
     * The mark of a required option in a help.
     *
     * @since 1.1.0
     */
    DETAIL_REQUIRED("required"),

    /**
     * The choices of an option in a help. Placeholders: `{choices}`.
     *
     * @since 1.1.0
     */
    DETAIL_CHOICES("one of: {choices}"),

    /**
     * The default of an option in a help. Placeholders: `{value}`.
     *
     * @since 1.1.0
     */
    DETAIL_DEFAULT("default: {value}"),

    /**
     * The mark of an option that may be repeated in a help.
     *
     * @since 1.1.0
     */
    DETAIL_REPEATABLE("repeatable"),

    /**
     * The environment variable of an option in a help. Placeholders: `{variable}`.
     *
     * @since 1.1.0
     */
    DETAIL_ENVIRONMENT("env: {variable}"),

    /**
     * The mark of a deprecated option or command in a help.
     *
     * @since 1.1.0
     */
    DETAIL_DEPRECATED("deprecated"),

    /**
     * The label before an error.
     *
     * @since 1.1.0
     */
    ERROR_LABEL("error:"),

    /**
     * The label before a warning.
     *
     * @since 1.1.0
     */
    WARNING_LABEL("warning:"),

    /**
     * The hint below the problems of a command line. Placeholders: `{command}`.
     *
     * @since 1.1.0
     */
    SEE_HELP("Run {command} for usage."),

    /**
     * A problem with the closest name that exists. Placeholders: `{problem}`, `{candidate}`.
     *
     * @since 1.1.0
     */
    SUGGESTION("{problem}; did you mean {candidate}?"),

    /**
     * A command line beyond `Limits.MAX_ARGUMENTS`. Placeholders: `{count}`, `{limit}`.
     *
     * @since 1.1.0
     */
    TOO_MANY_ARGUMENTS("the command line has {count} arguments, more than {limit}"),

    /**
     * An argument beyond `Limits.MAX_ARGUMENT_LENGTH`. Placeholders: `{position}`, `{limit}`.
     *
     * @since 1.1.0
     */
    ARGUMENT_TOO_LONG("argument {position} is longer than {limit} characters"),

    /**
     * An option the command does not declare. Placeholders: `{option}`.
     *
     * @since 1.1.0
     */
    UNKNOWN_OPTION("unknown option {option}"),

    /**
     * A subcommand the command does not declare. Placeholders: `{command}`.
     *
     * @since 1.1.0
     */
    UNKNOWN_COMMAND("unknown command {command}"),

    /**
     * An unknown subcommand that may be the value of the unknown option before it, so it is not shown. Placeholders:
     * `{option}`.
     *
     * @since 1.1.0
     */
    UNKNOWN_COMMAND_AFTER_OPTION("unknown command after the unknown option {option}"),

    /**
     * An argument beyond the declared ones. Placeholders: `{argument}`.
     *
     * @since 1.1.0
     */
    UNEXPECTED_ARGUMENT("unexpected argument {argument}"),

    /**
     * An unexpected argument that may be the value of the unknown option before it, so it is not shown. Placeholders:
     * `{option}`.
     *
     * @since 1.1.0
     */
    UNEXPECTED_ARGUMENT_AFTER_OPTION("unexpected argument after the unknown option {option}"),

    /**
     * An option without its value. Placeholders: `{option}`.
     *
     * @since 1.1.0
     */
    VALUE_NEEDED("option {option} needs a value"),

    /**
     * An option with fewer values than it takes. Placeholders: `{option}`, `{count}`.
     *
     * @since 1.1.0
     */
    VALUES_NEEDED("option {option} needs {count} values"),

    /**
     * A flag with a value. Placeholders: `{option}`.
     *
     * @since 1.1.0
     */
    NO_VALUE_TAKEN("flag {option} takes no value"),

    /**
     * An option that may be given once only. Placeholders: `{option}`.
     *
     * @since 1.1.0
     */
    GIVEN_TWICE("option {option} is given more than once"),

    /**
     * An option beyond its limit. Placeholders: `{option}`, `{limit}`.
     *
     * @since 1.1.0
     */
    GIVEN_TOO_OFTEN("option {option} is given more than {limit} times"),

    /**
     * Two names of one option that contradict each other. Placeholders: `{first}`, `{second}`.
     *
     * @since 1.1.0
     */
    CONTRADICTION("{first} and {second} exclude each other"),

    /**
     * A chained command that is given twice. Placeholders: `{command}`.
     *
     * @since 1.1.0
     */
    COMMAND_REPEATED("command {command} is given more than once"),

    /**
     * A value its converter or a rule refuses. Placeholders: `{name}`, `{value}`, `{reason}`.
     *
     * @since 1.1.0
     */
    INVALID_VALUE("invalid value for {name}: {value} {reason}"),

    /**
     * A value from an environment variable or a source its converter or a rule refuses. Placeholders: `{name}`,
     * `{origin}`, `{value}`, `{reason}`.
     *
     * @since 1.1.0
     */
    INVALID_VALUE_FROM("invalid value for {name} in {origin}: {value} {reason}"),

    /**
     * The name of an environment variable as the origin of a value. Placeholders: `{variable}`.
     *
     * @since 1.1.0
     */
    ENVIRONMENT_VARIABLE("the environment variable {variable}"),

    /**
     * The name of a value source as the origin of a value. Placeholders: `{source}`.
     *
     * @since 1.1.0
     */
    VALUE_SOURCE("the source {source}"),

    /**
     * The reason of a converter that gives none. Placeholders: `{type}`.
     *
     * @since 1.1.0
     */
    UNREADABLE("could not be read as {type}"),

    /**
     * The reason of a rule that failed, or that refused a sensitive value.
     *
     * @since 1.1.0
     */
    NOT_ALLOWED("is not allowed"),

    /**
     * A warning of a rule about a value. Placeholders: `{name}`, `{reason}`.
     *
     * @since 1.1.0
     */
    VALUE_WARNING("{name}: {reason}"),

    /**
     * A value that is split into more parts than klix reads. Placeholders: `{name}`, `{limit}`.
     *
     * @since 1.1.0
     */
    TOO_MANY_VALUES("{name} has more than {limit} values"),

    /**
     * The reason why a value is no pair.
     *
     * @since 1.1.0
     */
    NO_PAIR("is not of the form key=value"),

    /**
     * A key that is given twice. Placeholders: `{name}`, `{key}`.
     *
     * @since 1.1.0
     */
    PAIR_REPEATED("{name} has the key {key} more than once"),

    /**
     * Fewer values than an argument takes. Placeholders: `{argument}`, `{count}`.
     *
     * @since 1.1.0
     */
    TOO_FEW_ARGUMENTS("argument {argument} needs at least {count} values"),

    /**
     * More values than an argument takes, after they were split. Placeholders: `{argument}`, `{count}`.
     *
     * @since 1.1.0
     */
    TOO_MANY_ARGUMENT_VALUES("argument {argument} takes at most {count} values"),

    /**
     * A required argument that is not given. Placeholders: `{argument}`.
     *
     * @since 1.1.0
     */
    MISSING_ARGUMENT("missing argument {argument}"),

    /**
     * A required option that is not given. Placeholders: `{option}`.
     *
     * @since 1.1.0
     */
    MISSING_OPTION("missing option {option}"),

    /**
     * A required option that neither the command line nor the environment gives. Placeholders: `{option}`,
     * `{variable}`.
     *
     * @since 1.1.0
     */
    MISSING_OPTION_AND_VARIABLE("missing option {option} and its environment variable {variable} is not set"),

    /**
     * An environment variable beyond `Limits.MAX_ARGUMENT_LENGTH`. Placeholders: `{variable}`, `{limit}`.
     *
     * @since 1.1.0
     */
    VARIABLE_TOO_LONG("the environment variable {variable} is longer than {limit} characters"),

    /**
     * A value source that failed. Placeholders: `{source}`, `{option}`.
     *
     * @since 1.1.0
     */
    SOURCE_FAILED("the source {source} could not be read for {option}"),

    /**
     * A value source beyond the limits of klix. Placeholders: `{source}`, `{option}`.
     *
     * @since 1.1.0
     */
    SOURCE_TOO_LARGE("the source {source} gives more for {option} than klix reads"),

    /**
     * The warning about a sensitive option on the command line. Placeholders: `{option}`, `{variable}`.
     *
     * @since 1.1.0
     */
    EXPOSED(
        "{option} was given on the command line, where other users of this machine can see it; prefer " +
            "the environment variable {variable}",
    ),

    /**
     * The warning about a deprecated option or command. Placeholders: `{name}`.
     *
     * @since 1.1.0
     */
    DEPRECATED("{name} is deprecated"),

    /**
     * The warning about a deprecated option or command with the advice of its author. Placeholders: `{name}`,
     * `{advice}`.
     *
     * @since 1.1.0
     */
    DEPRECATED_WITH_ADVICE("{name} is deprecated: {advice}"),

    /**
     * Options of which one at most may be given. Placeholders: `{names}`.
     *
     * @since 1.1.0
     */
    EXCLUSIVE("{names} exclude each other"),

    /**
     * Options of which one must be given. Placeholders: `{names}`.
     *
     * @since 1.1.0
     */
    ONE_NEEDED("one of {names} is needed"),

    /**
     * An option that is given without the ones it needs. Placeholders: `{option}`, `{names}`.
     *
     * @since 1.1.0
     */
    OTHERS_NEEDED("option {option} needs {names}"),

    /**
     * Options of which only some are given. Placeholders: `{names}`.
     *
     * @since 1.1.0
     */
    TOGETHER("{names} are given together or not at all"),

    /**
     * An option that belongs to another choice. Placeholders: `{option}`, `{condition}`.
     *
     * @since 1.1.0
     */
    ONLY_WITH("option {option} is only allowed with {condition}"),

    /**
     * An option that belongs to the absence of a flag. Placeholders: `{option}`, `{condition}`.
     *
     * @since 1.1.0
     */
    ONLY_WITHOUT("option {option} is only allowed without {condition}"),

    /**
     * An argument file that could not be read. Placeholders: `{file}`.
     *
     * @since 1.1.0
     */
    ARGUMENT_FILE_FAILED("the argument file {file} could not be read"),

    /**
     * An argument file beyond `Limits.MAX_ARGUMENT_FILE_LENGTH`. Placeholders: `{file}`, `{limit}`.
     *
     * @since 1.1.0
     */
    ARGUMENT_FILE_TOO_LARGE("the argument file {file} is longer than {limit} characters"),

    /**
     * An argument file with an open quotation mark. Placeholders: `{file}`.
     *
     * @since 1.1.0
     */
    ARGUMENT_FILE_UNFINISHED("the argument file {file} ends inside a quotation"),

    /**
     * The error of a prompt that was cancelled.
     *
     * @since 1.1.0
     */
    CANCELLED("cancelled"),

    /**
     * The hint below a prompt without an answer.
     *
     * @since 1.1.0
     */
    ANSWER_NEEDED("enter a value"),

    /**
     * The choice of a prompt that gives no value.
     *
     * @since 1.1.0
     */
    NO_CHOICE("(none)"),

    /**
     * The hint of a prompt whose answer is not shown while it is typed.
     *
     * @since 1.1.0
     */
    TYPING_HIDDEN("(typing is hidden)"),

    /**
     * The hint of a prompt with a default answer. Placeholders: `{value}`.
     *
     * @since 1.1.0
     */
    PROMPT_DEFAULT("(default: {value})"),

    /**
     * The hint of a selection.
     *
     * @since 1.1.0
     */
    SELECT_HINT("↑/↓ enter"),

    /**
     * The hint of a selection of several choices.
     *
     * @since 1.1.0
     */
    MULTI_SELECT_HINT("↑/↓ space enter"),

    /**
     * The answer of a selection of several choices without any.
     *
     * @since 1.1.0
     */
    NOTHING_CHOSEN("none"),

    /**
     * The answer of a confirmed question.
     *
     * @since 1.1.0
     */
    YES("yes"),

    /**
     * The answer of a denied question.
     *
     * @since 1.1.0
     */
    NO("no"),

    /**
     * The hint after a repeated answer that differs.
     *
     * @since 1.1.0
     */
    ANSWERS_DIFFER("the answers differ, try again"),

    /**
     * The error of a prompt without a terminal. Placeholders: `{question}`.
     *
     * @since 1.1.0
     */
    NO_TERMINAL("cannot ask {question} without an interactive terminal"),

    /**
     * The error of an action that failed with an exception. Placeholders: `{command}`, `{type}`.
     *
     * @since 1.1.0
     */
    UNEXPECTED_FAILURE("{command} failed unexpectedly ({type})"),

    /**
     * The type of an exception without a name.
     *
     * @since 1.1.0
     */
    UNKNOWN_TYPE("an unknown type"),
}
