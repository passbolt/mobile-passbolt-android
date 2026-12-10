/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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

package com.passbolt.mobile.android.common.urimatcher

import com.passbolt.mobile.android.common.urimatcher.UrlMetadata.ProtocolValue
import timber.log.Timber

class AutofillUriMatcher(
    private val publicSuffixChecker: PublicSuffixChecker,
) {
    fun isMatching(
        autofillUrl: String?,
        uris: List<String>,
    ): Boolean = uris.any { isMatching(autofillUrl, it) }

    fun isMatching(
        autofillUrl: String?,
        resourceUrl: String?,
    ): Boolean {
        // not matching if any is null or empty
        if (autofillUrl.isNullOrEmpty() || resourceUrl.isNullOrEmpty()) return false

        return try {
            val autofillUrlMetadata = UrlMetadata.parse(autofillUrl)
            val resourceURL = UrlMetadata.parse(resourceUrl)

            val schemesMatch =
                autofillUrlMetadata.protocolValue == resourceURL.protocolValue ||
                    resourceURL.protocolValue == ProtocolValue.None
            val hostsMatch =
                autofillUrlMetadata.host == resourceURL.host ||
                    isSubdomainOfRegistrableHost(autofillUrlMetadata.host, resourceURL.host)
            val portsMatch =
                autofillUrlMetadata.port == resourceURL.port ||
                    resourceURL.port == UrlMetadata.Port.None

            schemesMatch && hostsMatch && portsMatch
        } catch (_: Exception) {
            Timber.e("Error during URL parsing")
            false
        }
    }

    private fun isSubdomainOfRegistrableHost(
        child: String,
        parent: String,
    ): Boolean = isSubdomain(child, parent) && !publicSuffixChecker.isPublicSuffix(parent)

    fun isSubdomain(
        child: String,
        parent: String,
    ): Boolean {
        val autofillHostParts = child.split(".").reversed()
        val resourceHostParts = parent.split(".").reversed()

        var autofillHostsIsResourceHostSubdomain = true

        try {
            resourceHostParts.forEachIndexed { index, resourceHostPart ->
                if (autofillHostParts[index] != resourceHostPart) {
                    autofillHostsIsResourceHostSubdomain = false
                }
            }
            return autofillHostsIsResourceHostSubdomain
        } catch (_: Exception) {
            // child has more parts than parent
            return false
        }
    }
}
