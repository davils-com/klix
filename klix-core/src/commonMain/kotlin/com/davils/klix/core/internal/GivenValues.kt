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

import com.davils.klix.core.Limits
import com.davils.klix.core.Message

internal class GivenValues(private val wording: Wording) {
    private val texts: MutableMap<ValueSpec<*, *>, MutableList<String>> = linkedMapOf()
    private val impliedValues: MutableSet<ValueSpec<*, *>> = mutableSetOf()
    private val concealedValues: MutableSet<ValueSpec<*, *>> = mutableSetOf()

    val raw: Map<ValueSpec<*, *>, List<String>> get() = texts.mapValues { [_, given] -> given.toList() }

    val implied: Set<ValueSpec<*, *>> get() = impliedValues.toSet()

    val concealed: Set<ValueSpec<*, *>> get() = concealedValues.toSet()

    fun isGiven(value: ValueSpec<*, *>): Boolean = value in texts

    fun isFull(value: ValueSpec<*, *>): Boolean = texts[value].orEmpty().size >= Limits.MAX_REPEATS

    fun record(value: ValueSpec<*, *>, added: List<String>): String? {
        val problem = repetitionProblem(value) ?: contradictionProblem(value, added)
        if (problem == null) texts.getOrPut(value) { mutableListOf() } += added
        return problem
    }

    fun recordImplied(value: ValueSpec<*, *>): String? {
        val problem = record(value, added = emptyList())
        if (problem == null) impliedValues += value
        return problem
    }

    fun conceal(value: ValueSpec<*, *>) {
        concealedValues += value
    }

    private fun repetitionProblem(value: ValueSpec<*, *>): String? {
        val option = "option" to shown(value.displayName)
        val twice = wording.text(Message.GIVEN_TWICE, option).takeIf { !value.kind.isRepeatable && isGiven(value) }
        return twice
            ?: wording.text(Message.GIVEN_TOO_OFTEN, option, "limit" to Limits.MAX_REPEATS).takeIf { isFull(value) }
    }

    private fun contradictionProblem(value: ValueSpec<*, *>, added: List<String>): String? {
        val earlier = texts[value]?.firstOrNull() ?: return null
        val name = added.firstOrNull().orEmpty()
        val problem = wording.text(Message.CONTRADICTION, "first" to shown(earlier), "second" to shown(name))
        return problem.takeIf { value.meaningOf(earlier) != value.meaningOf(name) }
    }
}
