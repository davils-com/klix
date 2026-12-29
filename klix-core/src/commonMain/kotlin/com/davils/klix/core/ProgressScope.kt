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
@file:OptIn(ExperimentalAtomicApi::class)

package com.davils.klix.core

import com.davils.kore.core.annotation.DavilsDsl
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update

/**
 * The scope of work whose progress [RunScope.progress] shows.
 *
 * It is safe to use from several threads.
 *
 * @property total how much there is to do.
 * @since 1.1.0
 */
@DavilsDsl
public class ProgressScope internal constructor(public val total: Long) {
    private val counted: AtomicLong = AtomicLong(0L)

    /**
     * How much is done, between zero and [total].
     *
     * @since 1.1.0
     */
    public val done: Long get() = counted.load()

    /**
     * Adds to what is done. What goes beyond [total] is not counted.
     *
     * @param by how much more is done, not negative.
     * @throws IllegalArgumentException if [by] is negative.
     * @since 1.1.0
     */
    public fun advance(by: Long = 1L) {
        require(by >= 0L) { "Progress never goes back, but was advanced by $by" }
        counted.update { current -> current + by.coerceAtMost(total - current) }
    }
}
