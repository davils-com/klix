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

private const val FAILED: Long = -1

internal fun interface ForeignFunctions {
    fun call(function: ForeignFunction, arguments: List<Any>): Any?
}

internal fun ForeignFunctions.callForNumber(function: ForeignFunction, vararg arguments: Any): Long =
    (call(function = function, arguments = arguments.toList()) as? Number)?.toLong() ?: FAILED
