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
@file:OptIn(DavilsInternal::class)

package com.davils.klix.core.internal

import com.davils.klix.core.Message
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

internal fun deprecationWarning(name: String, advice: String, wording: Wording): String {
    val plain = wording.text(Message.DEPRECATED, "name" to name).takeIf { advice.isEmpty() }
    return plain ?: wording.text(Message.DEPRECATED_WITH_ADVICE, "name" to name, "advice" to SafeText.text(advice))
}
