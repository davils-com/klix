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

internal class ValueDetails(
    val presentation: ValuePresentation,
    val origins: ValueOrigins,
    val asking: ValueQuestion?,
    val suggesting: Suggesting,
    val isSensitive: Boolean,
    val isSkippingPrompts: Boolean,
) {
    val description: String get() = presentation.description
    val question: String? get() = asking?.text

    fun concealed(): ValueDetails = ValueDetails(
        presentation = presentation,
        origins = origins,
        asking = asking,
        suggesting = suggesting,
        isSensitive = true,
        isSkippingPrompts = isSkippingPrompts,
    )
}
