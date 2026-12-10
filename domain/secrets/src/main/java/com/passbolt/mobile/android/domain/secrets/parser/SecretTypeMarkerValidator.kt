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

package com.passbolt.mobile.android.domain.secrets.parser

import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.passbolt.mobile.android.domain.secrets.parser.SecretTypeMarker.Absent
import com.passbolt.mobile.android.domain.secrets.parser.SecretTypeMarker.NotAJsonObject
import com.passbolt.mobile.android.domain.secrets.parser.SecretTypeMarker.NotAString
import com.passbolt.mobile.android.domain.secrets.parser.SecretTypeMarker.Slug
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import timber.log.Timber

class SecretTypeMarkerValidator {
    fun isSecretOfResourceType(
        contentType: ContentType,
        decryptedSecret: String,
    ): Boolean {
        val marker = typeMarker(decryptedSecret)
        return if (contentType.isSimplePassword()) {
            isAcceptedAsPlainPassword(contentType, marker)
        } else {
            isAcceptedAsStructuredSecret(contentType, marker)
        }
    }

    private fun isAcceptedAsPlainPassword(
        contentType: ContentType,
        marker: SecretTypeMarker,
    ): Boolean =
        when (marker) {
            NotAJsonObject, Absent, NotAString -> true
            is Slug -> isNotPasskeyMarker(contentType, marker)
        }

    private fun isNotPasskeyMarker(
        contentType: ContentType,
        marker: Slug,
    ): Boolean {
        val isPasskeyMarker = marker.value == V5Passkey.slug
        if (isPasskeyMarker) {
            Timber.e("Secret refused: a passkey secret was received for the %s resource type", contentType.slug)
        }
        return !isPasskeyMarker
    }

    private fun isAcceptedAsStructuredSecret(
        contentType: ContentType,
        marker: SecretTypeMarker,
    ): Boolean =
        when (marker) {
            NotAJsonObject, Absent -> true
            NotAString -> {
                Timber.e("Secret refused: the resource type marker of the %s secret is not a string", contentType.slug)
                false
            }
            is Slug -> isMarkerOfResourceType(contentType, marker)
        }

    private fun isMarkerOfResourceType(
        contentType: ContentType,
        marker: Slug,
    ): Boolean {
        val isMarkerOfResourceType = marker.value == contentType.slug
        if (!isMarkerOfResourceType) {
            Timber.e("Secret refused: the secret is marked for another resource type than %s", contentType.slug)
        }
        return isMarkerOfResourceType
    }

    private fun typeMarker(decryptedSecret: String): SecretTypeMarker =
        when (val secretMembers = jsonObjectOrNull(decryptedSecret)) {
            null -> NotAJsonObject
            else -> typeMarker(secretMembers)
        }

    private fun typeMarker(secretMembers: JsonObject): SecretTypeMarker =
        when (val marker = secretMembers.get(RESOURCE_TYPE_SLUG)) {
            null -> Absent
            is JsonPrimitive -> if (marker.isString) Slug(marker.asString) else NotAString
            else -> NotAString
        }

    private fun jsonObjectOrNull(decryptedSecret: String): JsonObject? =
        try {
            JsonParser.parseString(decryptedSecret) as? JsonObject
        } catch (_: JsonParseException) {
            null
        }

    private companion object {
        private const val RESOURCE_TYPE_SLUG = "resource_type_slug"
    }
}
