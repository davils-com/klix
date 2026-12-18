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

import com.davils.klix.core.fixture.FakeFunctions
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG

private const val ANSWER: Int = 7
private const val WORD: String = "klix"

private val strlen: ForeignFunction =
    ForeignFunction(name = "strlen", descriptor = FunctionDescriptor.of(JAVA_LONG, ADDRESS))
private val answering: ForeignFunction =
    ForeignFunction(name = "answering", descriptor = FunctionDescriptor.of(JAVA_INT))

class ForeignFunctionsTest : FunSpec({
    context("callForNumber") {
        test("widens the int a function returns") {
            val functions = FakeFunctions(answers = mapOf(answering.name to { _ -> ANSWER }))

            functions.callForNumber(answering) shouldBe ANSWER.toLong()
        }

        test("fails closed when a function returns no number") {
            val functions = FakeFunctions(answers = mapOf(answering.name to { _ -> MemorySegment.NULL }))

            functions.callForNumber(answering) shouldBe -1L
        }
    }

    context("systemFunctions") {
        test("calls a function of the C library") {
            val length = Arena.ofConfined().use { arena ->
                systemFunctions(null).callForNumber(strlen, arena.allocateFrom(WORD))
            }

            length shouldBe WORD.length.toLong()
        }

        test("looks a library up only when a function is first called") {
            val functions = systemFunctions("klix-no-such-library")

            shouldThrow<IllegalArgumentException> { functions.call(strlen, listOf(MemorySegment.NULL)) }
        }
    }
})
