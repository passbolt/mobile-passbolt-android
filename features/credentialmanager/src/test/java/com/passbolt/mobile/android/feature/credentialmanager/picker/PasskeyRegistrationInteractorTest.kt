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
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.decodeBase64Url
import com.passbolt.mobile.android.core.webauthn.sha256
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.CannotCreateWithCurrentConfig
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyDeleted
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyModified
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.CREATION_OPTIONS_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.OWN_SERVER_REFUSED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEYS_DISABLED_BY_ADMINISTRATOR
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_ALREADY_EXISTS
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_INVALID
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.DeletedMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MalformedRequest
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MetadataKeyToTrust
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.TypeNoLongerOffered
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.ui.NewMetadataKeyToTrustModel
import com.passbolt.mobile.android.ui.TrustedKeyDeletedModel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

internal class PasskeyRegistrationInteractorTest : PasskeyRegistrationInteractorTestSetup() {
    @Test
    fun `a malformed creation request is reported as malformed and nothing is generated or created`() =
        runTest {
            assertThat(interactor.register("{", BROWSER)).isEqualTo(MalformedRequest)

            verifyNoInteractions(callerVerifier, passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
        }

    @Test
    fun `a native app request without a relying party id is refused as not allowed`() =
        runTest {
            assertThat(interactor.register(creationRequest(rpId = null), NATIVE_APP)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))

            verifyNoInteractions(callerVerifier, passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
        }

    @Test
    fun `a browser request without a relying party id uses the browser host`() =
        runTest {
            val browser = CallerIdentity(Browser("https://login.example.com"), listOf(FINGERPRINT))

            val registration = interactor.register(creationRequest(rpId = null), browser)

            assertThat(registration).isInstanceOf(Registered::class.java)
            assertThat(createdMetadata().passkey?.rpId).isEqualTo("login.example.com")
            verify(callerVerifier).isAllowed("login.example.com", browser)
        }

    @Test
    fun `a request that accepts no ES256 is refused before the caller is verified`() =
        runTest {
            val registration = interactor.register(creationRequest(algorithms = listOf(RS256)), BROWSER)

            assertThat(registration).isEqualTo(Refused(CREATION_OPTIONS_NOT_SUPPORTED))
            verifyNoInteractions(
                callerVerifier,
                ownServerMatcher,
                passkeyCandidatesProvider,
                resourceAccessInteractor,
                passkeyKeyMaterialGenerator,
                resourceCreateActionsInteractor,
            )
        }

    @Test
    fun `a native caller refused by asset links is refused before the excluded credentials are checked`() =
        runTest {
            whenever { callerVerifier.isAllowed(RP_ID, NATIVE_APP) }.thenReturn(false)

            assertThat(interactor.register(creationRequest(), NATIVE_APP)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))

            verifyNoInteractions(
                passkeyCandidatesProvider,
                resourceAccessInteractor,
                passkeyKeyMaterialGenerator,
                resourceCreateActionsInteractor,
            )
        }

    @Test
    fun `a relying party equal to the selected account host is refused before the caller is verified`() =
        runTest {
            whenever(ownServerMatcher.matches(RP_ID)).thenReturn(true)

            val registration = interactor.register(creationRequest(), NATIVE_APP)

            assertThat(registration).isEqualTo(Refused(OWN_SERVER_REFUSED))
            verifyNoInteractions(
                callerVerifier,
                passkeyCandidatesProvider,
                resourceAccessInteractor,
                passkeyKeyMaterialGenerator,
                resourceCreateActionsInteractor,
            )
        }

    @Test
    fun `an excluded credential held for the relying party is refused before the creation gate`() =
        runTest {
            val criteria = PasskeyMatchCriteria(RP_ID, listOf(EXCLUDED_CREDENTIAL_ID))
            whenever { passkeyCandidatesProvider.passkeysMatching(criteria) }.thenReturn(listOf(DEFAULT_PASSKEY))

            val registration = interactor.register(creationRequest(excludedCredentialIds = listOf(EXCLUDED_CREDENTIAL_ID)), BROWSER)

            assertThat(registration).isEqualTo(Refused(PASSKEY_ALREADY_EXISTS))
            verifyNoInteractions(resourceAccessInteractor, passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
        }

    @Test
    fun `excluded credentials are matched by the lower-cased relying party id and the normalised credential ids`() =
        runTest {
            val request = creationRequest(rpId = "Example.COM", excludedCredentialIds = listOf("$EXCLUDED_CREDENTIAL_ID=="))

            interactor.register(request, BROWSER)

            verify(passkeyCandidatesProvider).passkeysMatching(PasskeyMatchCriteria(RP_ID, listOf(EXCLUDED_CREDENTIAL_ID)))
        }

    @Test
    fun `excluded credentials passbolt does not hold do not block the registration`() =
        runTest {
            val registration = interactor.register(creationRequest(excludedCredentialIds = listOf(EXCLUDED_CREDENTIAL_ID)), BROWSER)

            assertThat(registration).isInstanceOf(Registered::class.java)
        }

    @Test
    fun `without excluded credentials the local passkeys are not consulted`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            verifyNoInteractions(passkeyCandidatesProvider)
        }

    @Test
    fun `creation not allowed at the root is a save failure before any key material is generated`() =
        runTest {
            whenever { resourceAccessInteractor.canCreateV5Resource(null) }.thenReturn(false)

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(Refused(PASSKEY_SAVE_FAILED))

            verifyNoInteractions(passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
        }

    @Test
    fun `every failed creation outcome is a save failure with no response`() =
        runTest {
            creationFailures().forEach { failure ->
                whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                    .thenReturn(flowOf(failure))

                assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(Refused(PASSKEY_SAVE_FAILED))
            }
        }

    @Test
    fun `a changed metadata key is reported with the key to trust and no response`() =
        runTest {
            val keyToTrust = mock<NewMetadataKeyToTrustModel>()
            whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                .thenReturn(flowOf(MetadataKeyModified(keyToTrust)))

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(MetadataKeyToTrust(keyToTrust))
        }

    @Test
    fun `a deleted trusted metadata key is reported with the deleted key and no response`() =
        runTest {
            val deletedKey = TrustedKeyDeletedModel(keyFingerprint = "fingerprint", signedUsername = "ada@passbolt.com", signedName = "Ada")
            whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                .thenReturn(flowOf(MetadataKeyDeleted(deletedKey)))

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(DeletedMetadataKey(deletedKey))
        }

    @Test
    fun `a passkey type the server no longer offers is reported as no longer offered with no response`() =
        runTest {
            whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                .thenReturn(flowOf(CannotCreateWithCurrentConfig))

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(TypeNoLongerOffered)
        }

    @Test
    fun `a relying party id that is not a host name is reported as malformed and nothing is generated or created`() =
        runTest {
            listOf("192.168.0.1", "example.com:8443", "example.com.", "example.c_m").forEach { rpId ->
                assertThat(interactor.register(creationRequest(rpId = rpId), BROWSER)).isEqualTo(MalformedRequest)
            }

            verifyNoInteractions(callerVerifier, passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
        }

    @Test
    fun `passkeys turned off by the administrator refuse the registration before the request is checked`() =
        runTest {
            whenever { isPasskeyProviderEnabledUseCase.execute(Unit) }
                .thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = false))

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(Refused(PASSKEYS_DISABLED_BY_ADMINISTRATOR))
            assertThat(interactor.register("{", NATIVE_APP)).isEqualTo(Refused(PASSKEYS_DISABLED_BY_ADMINISTRATOR))

            verifyNoInteractions(
                callerVerifier,
                ownServerMatcher,
                passkeyCandidatesProvider,
                resourceAccessInteractor,
                passkeyKeyMaterialGenerator,
                resourceCreateActionsInteractor,
            )
        }

    @Test
    fun `a request the checks accept gives no early refusal and nothing is verified, generated or created`() {
        assertThat(interactor.requestRefusal(creationRequest(), BROWSER)).isNull()

        verifyNoInteractions(
            callerVerifier,
            passkeyCandidatesProvider,
            resourceAccessInteractor,
            passkeyKeyMaterialGenerator,
            resourceCreateActionsInteractor,
        )
    }

    @Test
    fun `the early refusal gives the result the registration would give for a request the checks refuse`() {
        assertThat(interactor.requestRefusal(creationRequest(rpId = "github.io"), BROWSER)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))
        assertThat(interactor.requestRefusal(creationRequest(rpId = null), NATIVE_APP)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))
        assertThat(interactor.requestRefusal(creationRequest(rpId = "192.168.0.1"), BROWSER)).isEqualTo(MalformedRequest)
        assertThat(interactor.requestRefusal("{", BROWSER)).isEqualTo(MalformedRequest)

        verifyNoInteractions(callerVerifier, passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
    }

    @Test
    fun `a request for a cross-platform authenticator or with a required large blob is refused and nothing is created`() =
        runTest {
            listOf(
                creationRequestWith("authenticatorSelection", """{"authenticatorAttachment":"cross-platform"}"""),
                creationRequestWith("extensions", """{"largeBlob":{"support":"required"}}"""),
            ).forEach { request ->
                assertThat(interactor.requestRefusal(request, BROWSER)).isEqualTo(Refused(CREATION_OPTIONS_NOT_SUPPORTED))
                assertThat(interactor.register(request, BROWSER)).isEqualTo(Refused(CREATION_OPTIONS_NOT_SUPPORTED))
            }
            verifyNoInteractions(callerVerifier, passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
        }

    private fun creationRequestWith(
        member: String,
        value: String,
    ): String =
        JsonParser
            .parseString(creationRequest())
            .asJsonObject
            .apply { add(member, JsonParser.parseString(value)) }
            .toString()

    @Test
    fun `the early refusal covers a request that accepts no ES256 and a request for the selected account host`() {
        whenever(ownServerMatcher.matches("passbolt.example.com")).thenReturn(true)

        assertThat(interactor.requestRefusal(creationRequest(algorithms = listOf(RS256)), BROWSER))
            .isEqualTo(Refused(CREATION_OPTIONS_NOT_SUPPORTED))
        assertThat(interactor.requestRefusal(creationRequest(rpId = "passbolt.example.com"), BROWSER))
            .isEqualTo(Refused(OWN_SERVER_REFUSED))

        verifyNoInteractions(callerVerifier, passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
    }

    @Test
    fun `a relying party id that is a public suffix is refused as not allowed and nothing is generated or created`() =
        runTest {
            listOf("github.io", "co.uk", "GitHub.IO").forEach { rpId ->
                assertThat(interactor.register(creationRequest(rpId = rpId), BROWSER)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))
            }

            verifyNoInteractions(callerVerifier, passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
        }

    @Test
    fun `a host under a public suffix is registered`() =
        runTest {
            val registration = interactor.register(creationRequest(rpId = "project.github.io"), BROWSER)

            assertThat(registration).isInstanceOf(Registered::class.java)
            assertThat(createdMetadata().passkey?.rpId).isEqualTo("project.github.io")
        }

    @Test
    fun `a mixed-case relying party id is verified and named in lower case and hashed as the request sent it`() =
        runTest {
            val registration = interactor.register(creationRequest(rpId = "Example.COM", rpName = null), NATIVE_APP) as Registered

            val response = JsonParser.parseString(registration.responseJson).asJsonObject
            val authenticatorData = decodeBase64Url(response["response"].asJsonObject["authenticatorData"].asString)
            verify(callerVerifier).isAllowed("example.com", NATIVE_APP)
            verify(ownServerMatcher).matches("example.com")
            assertThat(createdMetadata().name).isEqualTo(RP_ID)
            assertThat(authenticatorData.copyOfRange(0, 32)).isEqualTo("Example.COM".toByteArray().sha256())
        }

    @Test
    fun `evalByCredential in a creation request is refused as not supported before anything is generated`() =
        runTest {
            val extensions = JsonParser.parseString("""{"prf":{"evalByCredential":{}}}""").asJsonObject

            assertThat(interactor.register(creationRequest(extensions = extensions), BROWSER))
                .isEqualTo(Refused(PRF_REQUEST_NOT_SUPPORTED))

            verifyNoInteractions(
                passkeyCandidatesProvider,
                resourceAccessInteractor,
                passkeyKeyMaterialGenerator,
                resourceCreateActionsInteractor,
            )
        }

    @Test
    fun `a prf input that cannot be read is refused as invalid before anything is generated`() =
        runTest {
            assertThat(interactor.register(creationRequest(extensions = prfExtension(first = "***")), BROWSER))
                .isEqualTo(Refused(PRF_REQUEST_INVALID))

            verifyNoInteractions(
                passkeyCandidatesProvider,
                resourceAccessInteractor,
                passkeyKeyMaterialGenerator,
                resourceCreateActionsInteractor,
            )
        }

    @Test
    fun `a caller refused for the relying party is refused as not allowed even with an invalid prf input`() =
        runTest {
            whenever { callerVerifier.isAllowed(RP_ID, NATIVE_APP) }.thenReturn(false)

            assertThat(interactor.register(creationRequest(extensions = prfExtension(first = "***")), NATIVE_APP))
                .isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))
        }
}
