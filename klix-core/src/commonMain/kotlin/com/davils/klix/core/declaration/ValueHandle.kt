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
@file:OptIn(DavilsInternal::class, ExperimentalAtomicApi::class)

package com.davils.klix.core.declaration

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.reflect.KProperty

/**
 * The value of an argument, an option or a flag, read as a delegated property inside the action of its command.
 *
 * A [CommandBuilder] returns a handle for every value it declares; `val name by argument("name")` turns it into a
 * local property that the action reads. Each execution of a [com.davils.klix.core.Cli] declares its commands anew,
 * so a handle belongs to exactly one execution and never shows a value of another. A handle is safe to read from any
 * thread once its command line was read.
 *
 * @param T the type of the value.
 * @property name the name the value is known by in help and errors: its first long name, such as `--template`, or its
 * argument name in angle brackets, such as `<name>`.
 * @since 1.0.0
 */
public class ValueHandle<out T> internal constructor(public val name: String) {
    private val bound: AtomicReference<Bound<@UnsafeVariance T>?> = AtomicReference(null)
    private val withheld: AtomicBoolean = AtomicBoolean(false)

    /**
     * Returns the value this handle was given when its command line was read.
     *
     * @param thisRef the receiver of the delegated property, which is not used.
     * @param property the delegated property, which is not used.
     * @return the value, converted to its type, or its default.
     * @throws IllegalStateException if the value is read before its command line was read, such as while the
     * commands are declared, or if it is a required option that belongs to a choice that was not made, see
     * [CommandDeclarations.onlyWith].
     * @since 1.0.0
     */
    public operator fun getValue(thisRef: Any?, property: KProperty<*>): T {
        val current = checkNotNull(bound.load()) {
            "The value ${SafeText.quoted(name)} ${reasonOfAbsence()}"
        }
        return current.value
    }

    internal fun bind(value: @UnsafeVariance T) {
        check(bound.compareAndSet(expectedValue = null, newValue = Bound(value))) {
            "The value ${SafeText.quoted(name)} is bound twice"
        }
    }

    internal fun withhold() {
        withheld.store(true)
    }

    private fun reasonOfAbsence(): String {
        val early = "is read before its command line was read; read it inside run { }"
        val withoutChoice = "belongs to a choice that was not made; read it only when that choice was"
        return withoutChoice.takeIf { withheld.load() } ?: early
    }

    override fun toString(): String = "ValueHandle(${SafeText.quoted(name)})"

    private class Bound<out T>(val value: T)
}
