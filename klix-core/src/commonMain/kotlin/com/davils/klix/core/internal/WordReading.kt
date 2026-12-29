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

internal class WordReading(private val state: ReadingState) {
    private val words: MutableMap<CommandSpec, MutableList<GivenWord>> = linkedMapOf()

    fun readWord(token: String) {
        val isNextInChain = state.chaining != null && !hasRoom()
        val isCommand = state.current.subcommands.isNotEmpty() || isNextInChain
        if (isCommand) return readCommand(token)
        readArgument(token)
    }

    fun readArgument(token: String, isPassedOn: Boolean = false) {
        if (hasRoom()) {
            val isConcealed = state.isDoubtful || isPassedOn
            words.getOrPut(state.current) { mutableListOf() } += GivenWord(text = token, isConcealed = isConcealed)
            state.keepUnknown()
            return
        }
        state.refuseWord(
            token = token,
            plain = Message.UNEXPECTED_ARGUMENT,
            afterOption = Message.UNEXPECTED_ARGUMENT_AFTER_OPTION,
            subject = "argument",
        )
    }

    fun assign() {
        words.forEach { [command, given] ->
            assignedWords(command.arguments, given).forEach { [argument, words] -> record(argument, words) }
        }
    }

    fun hasRoom(): Boolean = words[state.current].orEmpty().size < capacityOf(state.current.arguments)

    fun nextArgument(): ValueSpec<*, *>? {
        val given = words[state.current].orEmpty()
        val assigned = assignedWords(state.current.arguments, given + GivenWord(text = "", isConcealed = false))
        return assigned.keys.lastOrNull().takeIf { hasRoom() }
    }

    private fun record(argument: ValueSpec<*, *>, words: List<GivenWord>) {
        state.given.record(argument, words.map { word -> word.text })
        if (words.any { word -> word.isConcealed }) state.given.conceal(argument)
    }

    private fun readCommand(token: String) {
        val parent = state.chaining ?: state.current
        val command = parent.commandNamed(token)
        if (command != null) return enter(parent, command)
        val alias = parent.aliasNamed(token) ?: return refuse(token, parent)
        state.cursor.insert(alias)
    }

    private fun refuse(token: String, parent: CommandSpec) {
        state.refuseCommand(token, parent)
        state.isStopped = true
    }

    private fun enter(parent: CommandSpec, command: CommandSpec) {
        if (command in state.chained) {
            state.refuse(Message.COMMAND_REPEATED, "command" to shown(command.name))
            state.isStopped = true
            return
        }
        if (parent.traits.isChaining) {
            state.chaining = parent
            state.chained += command
        }
        state.path += command
        state.isEmpty = true
    }
}
