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

package com.passbolt.mobile.android.feature.credentialmanager.picker

import com.google.common.truth.Truth.assertThat
import com.google.gson.JsonParser
import com.passbolt.mobile.android.core.webauthn.PassboltAaguid
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.decodeBase64Url
import com.passbolt.mobile.android.core.webauthn.sha256
import com.passbolt.mobile.android.core.webauthn.toBase64Url
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.JsonSchemaValidationFailure
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.serializers.jsonschema.SchemaEntity
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

internal class PasskeyRegistrationStoredResourceTest : PasskeyRegistrationInteractorTestSetup() {
    @Test
    fun `a passkey is created at the root with exactly the name, the username, one uri and the passkey fields`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            val expectedMetadata =
                """
                {
                    "name": "$RP_NAME",
                    "username": "$USER_NAME",
                    "uris": ["https://example.com"],
                    "passkey": {
                        "rp_id": "$RP_ID",
                        "credential_id": "$CREDENTIAL_ID_BASE64URL",
                        "user_handle": "$USER_HANDLE",
                        "prf_support": true
                    }
                }
                """.trimIndent()
            assertThat(JsonParser.parseString(requireNotNull(createdMetadata().json))).isEqualTo(JsonParser.parseString(expectedMetadata))
        }

    @Test
    fun `the secret carries exactly the members of the shared structure, bound to the metadata`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            val expectedSecret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-passkey",
                    "username": "$USER_NAME",
                    "passkey": {
                        "rp_id": "$RP_ID",
                        "credential_id": "$CREDENTIAL_ID_BASE64URL",
                        "algorithm": -7,
                        "private_key": "$pkcs8PrivateKeyBase64Url",
                        "user_display_name": "$USER_DISPLAY_NAME",
                        "hmac_credentials": {
                            "algorithm": "hmac-sha256",
                            "cred_with_uv": "$credWithUvBase64Url",
                            "cred_without_uv": "$credWithoutUvBase64Url"
                        }
                    }
                }
                """.trimIndent()
            assertThat(createdSecretMembers()).isEqualTo(JsonParser.parseString(expectedSecret))
        }

    @Test
    fun `the user name is stored once cut and equal in the metadata and in the secret`() =
        runTest {
            interactor.register(creationRequest(userName = "u".repeat(300)), BROWSER)

            assertThat(createdMetadata().username).isEqualTo("u".repeat(255))
            assertThat(createdSecretMembers()["username"].asString).isEqualTo("u".repeat(255))
        }

    @Test
    fun `a request without a user name stores an empty username in the metadata and in the secret`() =
        runTest {
            interactor.register(creationRequest(userName = null), BROWSER)

            assertThat(createdMetadata().username).isEmpty()
            assertThat(createdSecretMembers()["username"].asJsonPrimitive.isString).isTrue()
            assertThat(createdSecretMembers()["username"].asString).isEmpty()
        }

    @Test
    fun `a request without a user display name or with an empty one stores no user display name`() =
        runTest {
            listOf(null, "").forEach { userDisplayName ->
                interactor.register(creationRequest(userDisplayName = userDisplayName), BROWSER)

                assertThat(lastCreatedSecretMembers()["passkey"].asJsonObject.has("user_display_name")).isFalse()
            }
        }

    @Test
    fun `a user display name over 255 code points is stored cut and one of white space is stored as received`() =
        runTest {
            listOf("d".repeat(300) to "d".repeat(255), "   " to "   ").forEach { (userDisplayName, stored) ->
                interactor.register(creationRequest(userDisplayName = userDisplayName), BROWSER)

                assertThat(lastCreatedSecretMembers()["passkey"].asJsonObject["user_display_name"].asString).isEqualTo(stored)
            }
        }

    @Test
    fun `the secret names its algorithm as the number -7`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            val algorithm = createdSecretMembers()["passkey"].asJsonObject["algorithm"].asJsonPrimitive
            assertThat(algorithm.isNumber).isTrue()
            assertThat(algorithm.asInt).isEqualTo(ES256)
        }

    @Test
    fun `two different 32 byte seeds are generated and stored as hmac-sha256 credentials for every new passkey`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            val hmacCredentials = createdSecretMembers()["passkey"].asJsonObject["hmac_credentials"].asJsonObject
            assertThat(hmacCredentials.keySet()).containsExactly("algorithm", "cred_with_uv", "cred_without_uv")
            assertThat(hmacCredentials["algorithm"].asString).isEqualTo("hmac-sha256")
            assertThat(hmacCredentials["cred_with_uv"].asString).isEqualTo(credWithUvBase64Url)
            assertThat(hmacCredentials["cred_without_uv"].asString).isEqualTo(credWithoutUvBase64Url)
            assertThat(credWithUvBase64Url).hasLength(SEED_BASE64URL_LENGTH)
            assertThat(credWithoutUvBase64Url).hasLength(SEED_BASE64URL_LENGTH)
            assertThat(credWithUvBase64Url).isNotEqualTo(credWithoutUvBase64Url)
            verify(passkeyKeyMaterialGenerator, times(2)).generateHmacSeed()
        }

    @Test
    fun `a request without a relying party name and a user name stores the relying party id as name and an empty username`() =
        runTest {
            interactor.register(creationRequest(rpName = null, userName = null, userDisplayName = null), BROWSER)

            val metadata = createdMetadata()
            assertThat(metadata.name).isEqualTo(RP_ID)
            assertThat(metadata.username).isEmpty()
            assertThat(JsonParser.parseString(requireNotNull(metadata.json)).asJsonObject.keySet())
                .containsExactly("name", "username", "uris", "passkey")
        }

    @Test
    fun `a blank relying party name stores the relying party id as name`() =
        runTest {
            interactor.register(creationRequest(rpName = "   "), BROWSER)

            assertThat(createdMetadata().name).isEqualTo(RP_ID)
        }

    @Test
    fun `a relying party name and a user name over 255 code points are stored cut and the passkey is saved`() =
        runTest {
            val registration = interactor.register(creationRequest(rpName = "n".repeat(300), userName = "u".repeat(300)), BROWSER)

            assertThat(registration).isInstanceOf(Registered::class.java)
            assertThat(createdMetadata().name).isEqualTo("n".repeat(255))
            assertThat(createdMetadata().username).isEqualTo("u".repeat(255))
        }

    @Test
    fun `names of exactly 255 code points are stored as received`() =
        runTest {
            interactor.register(creationRequest(rpName = "n".repeat(255), userName = "u".repeat(255)), BROWSER)

            assertThat(createdMetadata().name).isEqualTo("n".repeat(255))
            assertThat(createdMetadata().username).isEqualTo("u".repeat(255))
        }

    @Test
    fun `a name is cut before a character that does not fit, not inside it`() =
        runTest {
            val combinedLetter = "é"

            interactor.register(
                creationRequest(
                    rpName = "n".repeat(254) + combinedLetter + "z",
                    userName = "u".repeat(254) + combinedLetter + "z",
                ),
                BROWSER,
            )

            assertThat(createdMetadata().name).isEqualTo("n".repeat(254))
            assertThat(createdMetadata().username).isEqualTo("u".repeat(254))
        }

    @Test
    fun `a relying party name that is cut to nothing stores the relying party id as name`() =
        runTest {
            interactor.register(creationRequest(rpName = "e" + "́".repeat(255)), BROWSER)

            assertThat(createdMetadata().name).isEqualTo(RP_ID)
        }

    @Test
    fun `a passkey created from a browser stores the origin of the page as its uri`() =
        runTest {
            listOf(
                "https://login.example.com" to "https://login.example.com",
                "https://example.com:8443" to "https://example.com:8443",
                "https://login.example.com/" to "https://login.example.com",
                "https://Login.Example.COM" to "https://login.example.com",
            ).forEach { (origin, storedUri) ->
                val browser = CallerIdentity(Browser(origin), listOf(FINGERPRINT))

                interactor.register(creationRequest(), browser)

                assertThat(lastCreatedMetadata().uris).containsExactly(storedUri)
            }
        }

    @Test
    fun `a passkey created from a page on localhost stores its http origin and port`() =
        runTest {
            val browser = CallerIdentity(Browser("http://localhost:3000"), listOf(FINGERPRINT))

            interactor.register(creationRequest(rpId = "localhost"), browser)

            assertThat(createdMetadata().uris).containsExactly("http://localhost:3000")
        }

    @Test
    fun `a passkey created from a native app stores https and the lower-cased relying party id as its uri`() =
        runTest {
            interactor.register(creationRequest(rpId = "Example.COM"), NATIVE_APP)

            assertThat(createdMetadata().uris).containsExactly("https://example.com")
        }

    @Test
    fun `a browser origin without a host stores https and the relying party id as its uri`() =
        runTest {
            val browser = CallerIdentity(Browser("nonsense"), listOf(FINGERPRINT))

            interactor.register(creationRequest(), browser)

            assertThat(createdMetadata().uris).containsExactly("https://example.com")
        }

    @Test
    fun `a mixed-case relying party id is stored in lower case in the uri, in the metadata and in the secret`() =
        runTest {
            val registration = interactor.register(creationRequest(rpId = "Example.COM"), BROWSER)

            assertThat(registration).isInstanceOf(Registered::class.java)
            assertThat(createdMetadata().uris).containsExactly("https://example.com")
            assertThat(createdMetadata().passkey?.rpId).isEqualTo(RP_ID)
            assertThat(createdSecretMembers()["passkey"].asJsonObject["rp_id"].asString).isEqualTo(RP_ID)
        }

    @Test
    fun `the registration response carries the credential id, the public key, the aaguid and the caller origin`() =
        runTest {
            val registration = interactor.register(creationRequest(), BROWSER) as Registered

            val response = JsonParser.parseString(registration.responseJson).asJsonObject
            val attestation = response["response"].asJsonObject
            val authenticatorData = decodeBase64Url(attestation["authenticatorData"].asString)
            val clientData = clientData(registration)
            assertThat(response["id"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
            assertThat(attestation["publicKey"].asString).isEqualTo(keyPair.public.encoded.toBase64Url())
            assertThat(authenticatorData.copyOfRange(0, 32)).isEqualTo(RP_ID.toByteArray().sha256())
            assertThat(authenticatorData[32]).isEqualTo(REGISTRATION_FLAGS)
            assertThat(authenticatorData.copyOfRange(33, 37)).isEqualTo(ByteArray(4))
            assertThat(authenticatorData.copyOfRange(37, 53)).isEqualTo(PassboltAaguid.bytes())
            assertThat(authenticatorData.copyOfRange(55, 87)).isEqualTo(CREDENTIAL_ID)
            assertThat(clientData["type"].asString).isEqualTo("webauthn.create")
            assertThat(clientData["challenge"].asString).isEqualTo(CHALLENGE)
            assertThat(clientData["origin"].asString).isEqualTo(BROWSER_ORIGIN)
        }

    @Test
    fun `a verified native caller is registered with its package name in the client data`() =
        runTest {
            val registration = interactor.register(creationRequest(), NATIVE_APP) as Registered

            val clientData = clientData(registration)
            assertThat(clientData["origin"].asString).isEqualTo(NATIVE_APP.caller.origin)
            assertThat(clientData["androidPackageName"].asString).isEqualTo(NATIVE_PACKAGE)
            verify(callerVerifier).isAllowed(RP_ID, NATIVE_APP)
        }

    @Test
    fun `the pkcs8 bytes and both seeds are wiped by the end of the registration`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            assertThat(pkcs8PrivateKey).isEqualTo(ByteArray(pkcs8PrivateKey.size))
            assertThat(credWithUv).isEqualTo(ByteArray(credWithUv.size))
            assertThat(credWithoutUv).isEqualTo(ByteArray(credWithoutUv.size))
            assertThat(createdSecret().passkey?.privateKey).isEqualTo(pkcs8PrivateKeyBase64Url)
        }

    @Test
    fun `the pkcs8 bytes and both seeds are wiped when the resource cannot be saved`() =
        runTest {
            whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                .thenReturn(flowOf(JsonSchemaValidationFailure(SchemaEntity.SECRET)))

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(Refused(PASSKEY_SAVE_FAILED))

            assertThat(pkcs8PrivateKey).isEqualTo(ByteArray(pkcs8PrivateKey.size))
            assertThat(credWithUv).isEqualTo(ByteArray(credWithUv.size))
            assertThat(credWithoutUv).isEqualTo(ByteArray(credWithoutUv.size))
        }
}
