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
package com.davils.klix.core.fixture

import com.davils.klix.core.internal.ForeignFunction
import com.davils.klix.core.internal.ForeignFunctions
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout

private const val UNANSWERED: Int = 0

internal class FakeFunctions(private val answers: Map<String, (arguments: List<Any>) -> Any> = emptyMap()) :
    ForeignFunctions {
    private val recordedCalls: MutableList<ForeignCall> = mutableListOf()

    val calls: List<ForeignCall> get() = recordedCalls

    fun callsOf(name: String): List<ForeignCall> = recordedCalls.filter { call -> call.function.name == name }

    override fun call(function: ForeignFunction, arguments: List<Any>): Any {
        recordedCalls.add(ForeignCall(function = function, arguments = arguments.map(::recorded)))
        val answer = answers[function.name] ?: return UNANSWERED
        return answer(arguments)
    }
}

private fun recorded(argument: Any): Any = (argument as? MemorySegment)?.let(::contentOf) ?: argument

private fun contentOf(segment: MemorySegment): Any {
    if (segment.byteSize() == 0L) return segment.address()
    return segment.toArray(ValueLayout.JAVA_BYTE).toList()
}
