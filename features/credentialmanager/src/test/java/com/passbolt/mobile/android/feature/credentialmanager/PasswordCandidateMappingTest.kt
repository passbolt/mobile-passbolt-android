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
import com.google.common.truth.Truth.assertWithMessage
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordAndDescription
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordDescriptionTotp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.Totp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5CustomFields
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5DefaultWithTotp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Note
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PinCodeStandalone
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5TotpStandalone
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import java.time.ZonedDateTime

class PasswordCandidateMappingTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(jsonModelModule)
        }

    @Test
    fun `a resource of every content type that holds a password becomes a candidate`() {
        listOf(
            PasswordString,
            PasswordAndDescription,
            PasswordDescriptionTotp,
            V5Default,
            V5DefaultWithTotp,
            V5PasswordString,
        ).forEach { contentType ->
            val resource = resource(contentType.slug, metadata(uris = listOf(URI)))

            val candidate = resource.toPasswordCandidate()

            assertWithMessage(contentType.slug).that(candidate).isNotNull()
            assertWithMessage(contentType.slug).that(candidate?.resource).isSameInstanceAs(resource)
            assertWithMessage(contentType.slug).that(candidate?.name).isEqualTo(NAME)
            assertWithMessage(contentType.slug).that(candidate?.userName).isEqualTo(USER_NAME)
            assertWithMessage(contentType.slug).that(candidate?.uris).containsExactly(URI)
        }
    }

    @Test
    fun `a resource of a content type without a password is not a candidate`() {
        listOf(V5Passkey, Totp, V5TotpStandalone, V5Note, V5PinCodeStandalone, V5CustomFields).forEach { contentType ->
            val candidate = resource(contentType.slug, metadata(uris = listOf(URI))).toPasswordCandidate()

            assertWithMessage(contentType.slug).that(candidate).isNull()
        }
    }

    @Test
    fun `the v5 uris and the v4 uri are both read`() {
        val metadata = metadata(uri = "https://v4.example.com", uris = listOf("https://a.example.com", "https://b.example.com"))

        val candidate = resource(V5Default.slug, metadata).toPasswordCandidate()

        assertThat(requireNotNull(candidate).uris)
            .containsExactly("https://a.example.com", "https://b.example.com", "https://v4.example.com")
            .inOrder()
    }

    @Test
    fun `a v4 resource is read from its single uri`() {
        val candidate = resource(PasswordAndDescription.slug, metadata(uri = URI)).toPasswordCandidate()

        assertThat(requireNotNull(candidate).uris).containsExactly(URI)
    }

    @Test
    fun `blank uris are dropped`() {
        val candidate = resource(V5Default.slug, metadata(uri = " ", uris = listOf("", URI, "  "))).toPasswordCandidate()

        assertThat(requireNotNull(candidate).uris).containsExactly(URI)
    }

    @Test
    fun `a resource without any uri is a candidate with no uris`() {
        val candidate = resource(V5Default.slug, metadata()).toPasswordCandidate()

        assertThat(requireNotNull(candidate).uris).isEmpty()
    }

    @Test
    fun `a missing user name becomes an empty one`() {
        val candidate = resource(V5Default.slug, metadata(userName = null)).toPasswordCandidate()

        assertThat(requireNotNull(candidate).userName).isEmpty()
    }

    @Test
    fun `a resource with a blank name stays a candidate while it has a user name`() {
        val candidate = resource(V5Default.slug, metadata(name = " ")).toPasswordCandidate()

        assertThat(requireNotNull(candidate).userName).isEqualTo(USER_NAME)
    }

    @Test
    fun `a resource with neither a name nor a user name cannot be labelled and is not a candidate`() {
        assertThat(resource(V5Default.slug, metadata(name = "", userName = null)).toPasswordCandidate()).isNull()
        assertThat(resource(V5Default.slug, metadata(name = " ", userName = " ")).toPasswordCandidate()).isNull()
    }

    private fun resource(
        slug: String,
        metadataJson: String,
    ) = ResourceUiModel(
        resourceId = "resource-id",
        resourceTypeId = "resource-type-id",
        slug = slug,
        folderId = null,
        permission = ResourcePermission.READ,
        favouriteId = null,
        modified = ZonedDateTime.now(),
        expiry = null,
        metadataKeyId = null,
        metadataKeyType = null,
        metadataJsonModel = MetadataJsonModel(metadataJson),
    )

    private fun metadata(
        name: String = NAME,
        userName: String? = USER_NAME,
        uri: String? = null,
        uris: List<String>? = null,
    ): String =
        listOfNotNull(
            """"name":"$name"""",
            userName?.let { """"username":"$it"""" },
            uri?.let { """"uri":"$it"""" },
            uris?.let { """"uris":${it.joinToString(",", "[", "]") { item -> "\"$item\"" }}""" },
        ).joinToString(",", "{", "}")

    private companion object {
        private const val NAME = "Example"
        private const val USER_NAME = "ada@passbolt.com"
        private const val URI = "https://example.com"
    }
}
