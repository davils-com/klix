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

import com.davils.klix.core.Message
import com.davils.klix.core.Shell

internal class ReadingState(val root: CommandSpec, argv: List<String>) {
    val wording: Wording = root.settings.wording
    val cursor: ArgumentCursor = ArgumentCursor(argv)
    val path: MutableList<CommandSpec> = mutableListOf(root)
    val chained: MutableList<CommandSpec> = mutableListOf()
    val given: GivenValues = GivenValues(wording)
    val problems: MutableList<String> = mutableListOf()
    var chaining: CommandSpec? = null
    var request: Request = Request.RUN
    var information: InformationSpec? = null
    var shell: Shell? = null
    var pendingOption: ValueSpec<*, *>? = null
    var isAfterDashes: Boolean = false
    var isStopped: Boolean = false
    var isEmpty: Boolean = true
    private var unknownBefore: String? = null
    private var unknownNow: String? = null

    val current: CommandSpec get() = path.last()
    val isReading: Boolean get() = request == Request.RUN && !isStopped && !cursor.isAtEnd

    fun advance() {
        isEmpty = false
        unknownBefore = unknownNow
        unknownNow = null
    }

    fun refuse(message: Message, vararg values: Pair<String, Any>) {
        problems += wording.text(message, *values)
    }

    fun refuseUnknownOption(name: String, mayHaveValue: Boolean) {
        unknownNow = name.takeIf { mayHaveValue }
        val problem = wording.text(Message.UNKNOWN_OPTION, "option" to shown(name))
        val candidates = optionCandidates(name)
        problems += withSuggestion(problem = problem, token = name, candidates = candidates, wording = wording)
    }

    fun refuseWord(token: String, plain: Message, afterOption: Message, subject: String) {
        val option = unknownBefore
        if (option == null) {
            refuse(plain, subject to shown(token))
            return
        }
        refuse(afterOption, "option" to shown(option))
    }

    fun refuseCommand(token: String, parent: CommandSpec) {
        if (unknownBefore != null) {
            refuseWord(
                token = token,
                plain = Message.UNKNOWN_COMMAND,
                afterOption = Message.UNKNOWN_COMMAND_AFTER_OPTION,
                subject = "command",
            )
            return
        }
        val problem = wording.text(Message.UNKNOWN_COMMAND, "command" to shown(token))
        val candidates = parent.visibleCommandNames
        problems += withSuggestion(problem = problem, token = token, candidates = candidates, wording = wording)
    }

    private fun optionCandidates(name: String): List<String> {
        val isLong = name.startsWith(LONG_PREFIX)
        return current.visibleOptionNames.filter { candidate -> candidate.startsWith(LONG_PREFIX) == isLong }
    }
}
