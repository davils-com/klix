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

import java.lang.foreign.Arena
import java.lang.foreign.Linker
import java.lang.foreign.SymbolLookup
import java.lang.invoke.MethodHandle
import java.util.concurrent.ConcurrentHashMap

internal fun systemFunctions(library: String?): ForeignFunctions {
    val lookup by lazy { lookupOf(library) }
    val handles = ConcurrentHashMap<String, MethodHandle>()
    return ForeignFunctions { function, arguments ->
        val handle = handles.computeIfAbsent(function.name) { linked(lookup = lookup, function = function) }
        handle.invokeWithArguments(arguments)
    }
}

private fun lookupOf(library: String?): SymbolLookup {
    if (library == null) return Linker.nativeLinker().defaultLookup()
    return SymbolLookup.libraryLookup(library, Arena.global())
}

private fun linked(lookup: SymbolLookup, function: ForeignFunction): MethodHandle {
    val linker = Linker.nativeLinker()
    val symbol = lookup.find(function.name).orElseThrow()
    val firstVariadic = function.firstVariadic ?: return linker.downcallHandle(symbol, function.descriptor)
    return linker.downcallHandle(symbol, function.descriptor, Linker.Option.firstVariadicArg(firstVariadic))
}
