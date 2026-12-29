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
package com.davils.klix.files.internal

import com.davils.katalog.files.FileLimits
import com.davils.katalog.files.FilePathProblem
import com.davils.katalog.files.PathStyle
import com.davils.kore.core.arguments.conversion.ConversionException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val DEVICE: String = "NUL"
private const val DOTTED: String = "notes."

class PathsTest : FunSpec({
    fun refusalOf(raw: String, style: PathStyle): String? =
        shouldThrow<ConversionException> { pathOf(raw, style) }.message

    test("every reason a path of Windows can be refused for is named") {
        mapOf(
            "" to "is an empty path",
            """\\server""" to "starts with an incomplete drive or share",
            """\\.\COM5""" to "names a device",
            "a?b" to "holds a character that no path may hold",
            DEVICE to "holds a name that Windows reserves for a device",
            DOTTED to "holds a name that ends with a dot or a space",
            "a".repeat(FileLimits.MAX_NAME_LENGTH + 1) to "holds a name that is too long",
            "a".repeat(FileLimits.MAX_PATH_LENGTH + 1) to "is too long for a path",
        ).forEach { (raw, reason) -> refusalOf(raw, PathStyle.Windows) shouldBe reason }
    }

    test("every problem has a reason of its own") {
        val reasons = FilePathProblem.entries.map(::reasonOf)

        reasons.distinct() shouldBe reasons
    }

    test("what only Windows forbids is a path elsewhere") {
        listOf(DEVICE, DOTTED).forEach { raw -> pathOf(raw, PathStyle.Posix).toString() shouldBe raw }
    }
})
