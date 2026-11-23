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

package com.passbolt.mobile.android.assetlinks

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.MATCHED
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.MISMATCH
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.NO_STATEMENT
import timber.log.Timber

internal object AssetLinksStatements {
    private const val LOGIN_CREDENTIALS_RELATION = "delegate_permission/common.get_login_creds"
    private const val ANDROID_APP_NAMESPACE = "android_app"
    private const val FINGERPRINT_SEPARATOR = ":"

    fun verdict(
        statementListJson: String,
        packageName: String,
        certificateFingerprints: List<String>,
    ): AssetLinksVerdict {
        val statements = parseStatementList(statementListJson) ?: return NO_STATEMENT
        val expectedFingerprints = certificateFingerprints.map(::normalizeFingerprint).toSet()
        val isListed =
            expectedFingerprints.isNotEmpty() &&
                statements.any { it.grantsLoginCredentialsTo(packageName, expectedFingerprints) }
        return if (isListed) MATCHED else MISMATCH
    }

    private fun parseStatementList(statementListJson: String): List<JsonObject>? =
        try {
            JsonParser
                .parseString(statementListJson)
                .takeIf { it.isJsonArray }
                ?.asJsonArray
                ?.filter { it.isJsonObject }
                ?.map { it.asJsonObject }
        } catch (exception: JsonParseException) {
            Timber.d("[AssetLinks] Statement list is not valid JSON: %s", exception.javaClass.simpleName)
            null
        }

    private fun JsonObject.grantsLoginCredentialsTo(
        packageName: String,
        expectedFingerprints: Set<String>,
    ): Boolean {
        val target = get("target")?.takeIf { it.isJsonObject }?.asJsonObject ?: return false
        return LOGIN_CREDENTIALS_RELATION in strings("relation") &&
            target.string("namespace") == ANDROID_APP_NAMESPACE &&
            target.string("package_name") == packageName &&
            target.strings("sha256_cert_fingerprints").map(::normalizeFingerprint).containsAll(expectedFingerprints)
    }

    private fun JsonObject.string(key: String): String? = get(key)?.takeIf { it.isString() }?.asString

    private fun JsonObject.strings(key: String): List<String> =
        get(key)
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?.mapNotNull { element -> element.takeIf { it.isString() }?.asString }
            .orEmpty()

    private fun JsonElement.isString() = isJsonPrimitive && asJsonPrimitive.isString

    private fun normalizeFingerprint(fingerprint: String) = fingerprint.replace(FINGERPRINT_SEPARATOR, "").trim().uppercase()
}
