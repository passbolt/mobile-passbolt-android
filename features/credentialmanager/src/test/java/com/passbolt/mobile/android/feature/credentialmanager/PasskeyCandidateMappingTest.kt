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
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import java.time.ZonedDateTime

class PasskeyCandidateMappingTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testCredentialManagerModule)
        }

    @Test
    fun `a passkey with complete metadata becomes a candidate`() {
        val resource = resource(V5Passkey.slug, passkeyMetadata())

        val candidate = requireNotNull(resource.toPasskeyCandidate())

        assertThat(candidate.resource).isSameInstanceAs(resource)
        assertThat(candidate.name).isEqualTo("Example")
        assertThat(candidate.rpId).isEqualTo(RP_ID)
        assertThat(candidate.credentialId).isEqualTo(CREDENTIAL_ID)
        assertThat(candidate.userName).isEqualTo(USER_NAME)
        assertThat(candidate.userHandle).isEqualTo(USER_HANDLE)
    }

    @Test
    fun `the relying party id is read from the metadata, not from the uris`() {
        val metadata = passkeyMetadata(rpId = "example.com", uris = listOf("https://login.example.com"))

        val candidate = resource(V5Passkey.slug, metadata).toPasskeyCandidate()

        assertThat(requireNotNull(candidate).rpId).isEqualTo("example.com")
    }

    @Test
    fun `a passkey without uris is still a candidate`() {
        assertThat(resource(V5Passkey.slug, passkeyMetadata(uris = null)).toPasskeyCandidate()).isNotNull()
        assertThat(resource(V5Passkey.slug, passkeyMetadata(uris = emptyList())).toPasskeyCandidate()).isNotNull()
    }

    @Test
    fun `the relying party id is taken as stored, without case folding`() {
        val candidate = resource(V5Passkey.slug, passkeyMetadata(rpId = "Login.Example.COM")).toPasskeyCandidate()

        assertThat(requireNotNull(candidate).rpId).isEqualTo("Login.Example.COM")
    }

    @Test
    fun `the credential id is normalised to unpadded base64url`() {
        val candidate = resource(V5Passkey.slug, passkeyMetadata(credentialId = "AAECAw==")).toPasskeyCandidate()

        assertThat(requireNotNull(candidate).credentialId).isEqualTo("AAECAw")
    }

    @Test
    fun `the user handle is normalised to unpadded base64url`() {
        val candidate = resource(V5Passkey.slug, passkeyMetadata(userHandle = "AAECAw==")).toPasskeyCandidate()

        assertThat(requireNotNull(candidate).userHandle).isEqualTo("AAECAw")
    }

    @Test
    fun `an absent user name becomes an empty one`() {
        val candidate = resource(V5Passkey.slug, passkeyMetadata(userName = null)).toPasskeyCandidate()

        assertThat(requireNotNull(candidate).userName).isEmpty()
    }

    @Test
    fun `a resource of another content type is not a candidate even with passkey metadata`() {
        assertThat(resource(V5Default.slug, passkeyMetadata()).toPasskeyCandidate()).isNull()
    }

    @Test
    fun `a passkey missing its relying party id, its credential id or its user handle is not a candidate`() {
        assertThat(resource(V5Passkey.slug, passkeyMetadata(rpId = null)).toPasskeyCandidate()).isNull()
        assertThat(resource(V5Passkey.slug, passkeyMetadata(rpId = "")).toPasskeyCandidate()).isNull()
        assertThat(resource(V5Passkey.slug, passkeyMetadata(credentialId = null)).toPasskeyCandidate()).isNull()
        assertThat(resource(V5Passkey.slug, passkeyMetadata(userHandle = null)).toPasskeyCandidate()).isNull()
    }

    @Test
    fun `a passkey whose credential id is not base64url or is empty is not a candidate`() {
        assertThat(resource(V5Passkey.slug, passkeyMetadata(credentialId = "***")).toPasskeyCandidate()).isNull()
        assertThat(resource(V5Passkey.slug, passkeyMetadata(credentialId = "")).toPasskeyCandidate()).isNull()
    }

    @Test
    fun `a passkey whose user handle is not base64url or is empty is not a candidate`() {
        assertThat(resource(V5Passkey.slug, passkeyMetadata(userHandle = "***")).toPasskeyCandidate()).isNull()
        assertThat(resource(V5Passkey.slug, passkeyMetadata(userHandle = "")).toPasskeyCandidate()).isNull()
    }

    @Test
    fun `a passkey whose credential id or user handle has a length that cannot decode is not a candidate`() {
        assertThat(resource(V5Passkey.slug, passkeyMetadata(credentialId = "Y3JlZGVudGlhbC1pZAaaa")).toPasskeyCandidate()).isNull()
        assertThat(resource(V5Passkey.slug, passkeyMetadata(userHandle = "dXNlci1oYW5kbGUaa")).toPasskeyCandidate()).isNull()
    }

    @Test
    fun `a passkey whose credential id or user handle has a line break is not a candidate`() {
        listOf("$CREDENTIAL_ID\\n", "$CREDENTIAL_ID\\n$CREDENTIAL_ID", "\\n$CREDENTIAL_ID").forEach { credentialId ->
            assertThat(resource(V5Passkey.slug, passkeyMetadata(credentialId = credentialId)).toPasskeyCandidate()).isNull()
        }
        listOf("$USER_HANDLE\\n", "$USER_HANDLE\\n$USER_HANDLE", "\\n$USER_HANDLE").forEach { userHandle ->
            assertThat(resource(V5Passkey.slug, passkeyMetadata(userHandle = userHandle)).toPasskeyCandidate()).isNull()
        }
    }

    @Test
    fun `the example of the specification is a candidate`() {
        val metadata =
            """
            {
                "object_type": "PASSBOLT_RESOURCE_METADATA",
                "resource_type_id": "c7a0a0f4-6f6b-5b4e-9f0d-3a1e2b9c4d50",
                "name": "example.com",
                "username": "alice@example.com",
                "passkey": {
                    "rp_id": "example.com",
                    "credential_id": "yuDS1TCepE-VXzAgRc2VJw",
                    "user_handle": "tgxcV0RS0EwaVt_lsRJB63GS0tUJcLPeJz5o2rlkG8M",
                    "prf_support": true
                },
                "uris": ["https://login.example.com"]
            }
            """.trimIndent()

        val candidate = requireNotNull(resource(V5Passkey.slug, metadata).toPasskeyCandidate())

        assertThat(candidate.rpId).isEqualTo("example.com")
        assertThat(candidate.credentialId).isEqualTo("yuDS1TCepE-VXzAgRc2VJw")
        assertThat(candidate.userName).isEqualTo("alice@example.com")
        assertThat(candidate.userHandle).isEqualTo("tgxcV0RS0EwaVt_lsRJB63GS0tUJcLPeJz5o2rlkG8M")
    }

    @Test
    fun `a passkey without its passkey member is not a candidate`() {
        val metadata = """{"object_type":"PASSBOLT_RESOURCE_METADATA","name":"Example","username":"$USER_NAME"}"""

        assertThat(resource(V5Passkey.slug, metadata).toPasskeyCandidate()).isNull()
    }

    @Test
    fun `a passkey whose passkey member is not an object is not a candidate`() {
        listOf("null", "\"$RP_ID\"", "1", "true", "[]").forEach { passkey ->
            val metadata = """{"name":"Example","username":"$USER_NAME","passkey":$passkey}"""

            assertWithMessage(passkey).that(resource(V5Passkey.slug, metadata).toPasskeyCandidate()).isNull()
        }
    }

    @Test
    fun `a passkey whose passkey member holds a member of the wrong type is not a candidate`() {
        listOf(
            """{"rp_id":{},"credential_id":"$CREDENTIAL_ID","user_handle":"$USER_HANDLE","prf_support":true}""",
            """{"rp_id":"$RP_ID","credential_id":[],"user_handle":"$USER_HANDLE","prf_support":true}""",
            """{"rp_id":"$RP_ID","credential_id":"$CREDENTIAL_ID","user_handle":{},"prf_support":true}""",
            """{"rp_id":"$RP_ID","credential_id":"$CREDENTIAL_ID","user_handle":"$USER_HANDLE","prf_support":{}}""",
        ).forEach { passkey ->
            val metadata = """{"name":"Example","username":"$USER_NAME","passkey":$passkey}"""

            assertWithMessage(passkey).that(resource(V5Passkey.slug, metadata).toPasskeyCandidate()).isNull()
        }
    }

    @Test
    fun `a passkey with unreadable metadata is not a candidate`() {
        assertThat(resource(V5Passkey.slug, "{ not json").toPasskeyCandidate()).isNull()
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

    private fun passkeyMetadata(
        uris: List<String>? = listOf("https://$RP_ID"),
        rpId: String? = RP_ID,
        credentialId: String? = CREDENTIAL_ID,
        userName: String? = USER_NAME,
        userHandle: String? = USER_HANDLE,
    ): String =
        listOfNotNull(
            """"object_type":"PASSBOLT_RESOURCE_METADATA"""",
            """"name":"Example"""",
            userName?.let { """"username":"$it"""" },
            uris?.let { """"uris":${it.joinToString(",", "[", "]") { uri -> "\"$uri\"" }}""" },
            """"passkey":${passkeyMembers(rpId, credentialId, userHandle)}""",
        ).joinToString(",", "{", "}")

    private fun passkeyMembers(
        rpId: String?,
        credentialId: String?,
        userHandle: String?,
    ): String =
        listOfNotNull(
            rpId?.let { """"rp_id":"$it"""" },
            credentialId?.let { """"credential_id":"$it"""" },
            userHandle?.let { """"user_handle":"$it"""" },
            """"prf_support":true""",
        ).joinToString(",", "{", "}")

    private companion object {
        private const val RP_ID = "example.com"
        private const val CREDENTIAL_ID = "Y3JlZGVudGlhbC1pZA"
        private const val USER_NAME = "ada@passbolt.com"
        private const val USER_HANDLE = "dXNlci1oYW5kbGU"
    }
}
