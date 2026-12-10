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

package com.passbolt.mobile.android.feature.credentialmanager

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import org.junit.Test
import java.time.ZonedDateTime

class PasskeyMatcherTest {
    private val matcher = PasskeyMatcher()

    @Test
    fun `matches only the exact relying party id`() {
        val candidate = candidate()

        assertThat(matcher.matches(candidate, PasskeyMatchCriteria("example.com", emptyList()))).isTrue()
        assertThat(matcher.matches(candidate, PasskeyMatchCriteria("login.example.com", emptyList()))).isFalse()
        assertThat(matcher.matches(candidate, PasskeyMatchCriteria("other.com", emptyList()))).isFalse()
        assertThat(matcher.matches(candidate, PasskeyMatchCriteria("com", emptyList()))).isFalse()
    }

    @Test
    fun `matches an allowed credential only when its id is listed`() {
        val candidate = candidate()

        assertThat(matcher.matches(candidate, PasskeyMatchCriteria("example.com", listOf(CREDENTIAL_ID)))).isTrue()
        assertThat(matcher.matches(candidate, PasskeyMatchCriteria("example.com", listOf(OTHER_CREDENTIAL_ID, CREDENTIAL_ID)))).isTrue()
        assertThat(matcher.matches(candidate, PasskeyMatchCriteria("example.com", listOf(OTHER_CREDENTIAL_ID)))).isFalse()
        assertThat(matcher.matches(candidate, PasskeyMatchCriteria("other.com", listOf(CREDENTIAL_ID)))).isFalse()
    }

    private fun candidate() =
        PasskeyCandidate(
            resource = resource(),
            name = "Example",
            rpId = RP_ID,
            credentialId = CREDENTIAL_ID,
            userName = "",
            userHandle = "dXNlci1oYW5kbGU",
        )

    private fun resource() =
        ResourceUiModel(
            resourceId = "resource-id",
            resourceTypeId = "resource-type-id",
            slug = V5Passkey.slug,
            folderId = null,
            permission = ResourcePermission.READ,
            favouriteId = null,
            modified = ZonedDateTime.now(),
            expiry = null,
            metadataKeyId = null,
            metadataKeyType = null,
            metadataJsonModel = MetadataJsonModel("{}"),
        )

    private companion object {
        private const val RP_ID = "example.com"
        private const val CREDENTIAL_ID = "Y3JlZGVudGlhbC1pZA"
        private const val OTHER_CREDENTIAL_ID = "b3RoZXItY3JlZGVudGlhbA"
    }
}
