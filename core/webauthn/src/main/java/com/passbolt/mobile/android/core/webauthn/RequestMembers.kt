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

import com.passbolt.mobile.android.core.webauthn.ParseResult.Malformed
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.ParseResult.RelyingPartyIdMissing

internal fun boundedBase64UrlOrNull(
    encoded: String,
    maxBytes: Int,
): String? {
    val bytes =
        try {
            decodeBase64Url(encoded)
        } catch (_: IllegalArgumentException) {
            return null
        }
    return if (bytes.isEmpty() || bytes.size > maxBytes) null else bytes.toBase64Url()
}

internal fun relyingPartyId(
    requested: String?,
    caller: WebAuthnCaller,
): ParseResult<String> =
    when {
        requested == null -> caller.relyingPartyIdFallback?.let { Parsed(it) } ?: RelyingPartyIdMissing
        requested.isBlank() -> Malformed
        else -> Parsed(requested)
    }

internal fun storableRelyingPartyIdOrNull(requested: String): String? {
    val lowerCased = requested.map { if (it in 'A'..'Z') it.lowercaseChar() else it }.joinToString("")
    return lowerCased.takeIf { it.length <= RELYING_PARTY_ID_MAX_LENGTH && RELYING_PARTY_ID_HOST.matches(it) }
}

private const val RELYING_PARTY_ID_MAX_LENGTH = 253

private const val HOST_LABEL = "[a-z0-9_](?:[a-z0-9_-]{0,61}[a-z0-9_])?"

private const val HOST_LAST_LABEL = "[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?"

private val RELYING_PARTY_ID_HOST = Regex("(?:$HOST_LABEL\\.)*$HOST_LAST_LABEL")
