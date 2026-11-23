/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2026 Passbolt SA
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General
 * Public License (AGPL) as published by the Free Software Foundation version 3.
 *
 * The name "Passbolt" is a registered trademark of Passbolt SA, and Passbolt SA hereby declines to grant a trademark
 * license to "Passbolt" pursuant to the GNU Affero General Public License version 3 Section 7(e), without a separate
 * agreement with Passbolt SA.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License along with this program. If not,
 * see GNU Affero General Public License v3 (http://www.gnu.org/licenses/agpl-3.0.html).
 *
 * @copyright Copyright (c) Passbolt SA (https://www.passbolt.com)
 * @license https://opensource.org/licenses/AGPL-3.0 AGPL License
 * @link https://www.passbolt.com Passbolt (tm)
 * @since v1.0
 */

package com.passbolt.mobile.android.core.webauthn

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive

internal object JsonMutations {
    fun mutationsOf(json: String): List<String> {
        val root = JsonParser.parseString(json).asJsonObject
        val mutations = mutableListOf<String>()

        fun mutate(path: List<String>) {
            mutations += root.deepCopy().also { it.removeAt(path) }.toString()
            REPLACEMENTS.forEach { replacement -> mutations += root.deepCopy().also { it.setAt(path, replacement()) }.toString() }
        }

        fun walk(
            element: JsonElement,
            path: List<String>,
        ) {
            when {
                element.isJsonObject ->
                    element.asJsonObject.entrySet().forEach { (key, value) ->
                        mutate(path + key)
                        walk(value, path + key)
                    }
                element.isJsonArray ->
                    element.asJsonArray.forEachIndexed { index, value ->
                        mutate(path + index.toString())
                        walk(value, path + index.toString())
                    }
            }
        }

        walk(root, emptyList())
        return mutations
    }

    private fun JsonObject.parentOf(path: List<String>): JsonElement =
        path.dropLast(1).fold(this as JsonElement) { element, segment ->
            if (element.isJsonArray) element.asJsonArray[segment.toInt()] else element.asJsonObject[segment]
        }

    private fun JsonObject.removeAt(path: List<String>) {
        val parent = parentOf(path)
        val last = path.last()
        if (parent.isJsonArray) parent.asJsonArray.remove(last.toInt()) else parent.asJsonObject.remove(last)
    }

    private fun JsonObject.setAt(
        path: List<String>,
        value: JsonElement,
    ) {
        val parent = parentOf(path)
        val last = path.last()
        if (parent.isJsonArray) parent.asJsonArray[last.toInt()] = value else parent.asJsonObject.add(last, value)
    }

    private val REPLACEMENTS: List<() -> JsonElement> =
        listOf(
            { JsonNull.INSTANCE },
            { JsonPrimitive(true) },
            { JsonPrimitive(1) },
            { JsonPrimitive(-7) },
            { JsonPrimitive(1.5) },
            { JsonPrimitive("") },
            { JsonPrimitive("x") },
            { JsonPrimitive("AAECAw") },
            { JsonArray() },
            { JsonObject() },
        )
}
