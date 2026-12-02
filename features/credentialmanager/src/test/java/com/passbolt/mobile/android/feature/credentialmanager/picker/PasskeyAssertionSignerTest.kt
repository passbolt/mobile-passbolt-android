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
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.passbolt.mobile.android.core.webauthn.AssertionResponseBuilder
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfEvaluator
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfValues
import com.passbolt.mobile.android.core.webauthn.PasskeyRequestOptionsParser
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Valid
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidator
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.core.webauthn.decodeBase64Url
import com.passbolt.mobile.android.core.webauthn.sha256
import com.passbolt.mobile.android.core.webauthn.toBase64Url
import com.passbolt.mobile.android.core.webauthn.webAuthnModule
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor.Companion.JSON_SECRET_LABEL
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractorFactory
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.DecryptionFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.FetchFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Success
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Unauthorized
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.CallerVerifier
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidate
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyMatcher
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.MalformedRequest
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.NoLongerMatching
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Signed
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_INVALID
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_VALIDATION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.time.ZonedDateTime

class PasskeyAssertionSignerTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnModule, jsonModelModule)
        }

    private val isPasskeyProviderEnabledUseCase = mock<IsPasskeyProviderEnabledUseCase>()
    private val passkeyCandidatesProvider = mock<PasskeyCandidatesProvider>()
    private val callerVerifier = mock<CallerVerifier>()
    private val secretPropertiesActionsInteractorFactory = mock<SecretPropertiesActionsInteractorFactory>()
    private val secretPropertiesActionsInteractor = mock<SecretPropertiesActionsInteractor>()

    private val keyPair = p256KeyPair()
    private val pkcs8PrivateKeyBase64Url = keyPair.private.encoded.toBase64Url()

    private val signer by lazy { signer(get<PasskeySecretValidator>()) }

    @Before
    fun setUp() {
        whenever { isPasskeyProviderEnabledUseCase.execute(Unit) }.thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = true))
        whenever { passkeyCandidatesProvider.passkeyById(RESOURCE_ID) }.thenReturn(passkey())
        whenever { callerVerifier.isAllowed(any(), any()) }.thenReturn(true)
        whenever(secretPropertiesActionsInteractorFactory.create(any())).thenReturn(secretPropertiesActionsInteractor)
        stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secretJson())))
    }

    @Test
    fun `a malformed get request is cancelled and nothing is loaded, verified or fetched`() =
        runTest {
            assertThat(signer.sign(RESOURCE_ID, "{", null, BROWSER)).isEqualTo(MalformedRequest)

            verifyNoInteractions(passkeyCandidatesProvider, callerVerifier, secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `a native app request without a relying party id is refused as not allowed`() =
        runTest {
            assertThat(signer.sign(RESOURCE_ID, getRequest(rpId = null), null, NATIVE_APP)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))

            verifyNoInteractions(passkeyCandidatesProvider, callerVerifier, secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `a browser request without a relying party id uses the browser host`() =
        runTest {
            val browser = CallerIdentity(Browser("https://example.com"), listOf(FINGERPRINT))

            val assertion = signer.sign(RESOURCE_ID, getRequest(rpId = null), null, browser)

            assertThat(assertion).isInstanceOf(Signed::class.java)
            verify(callerVerifier).isAllowed(RP_ID, browser)
        }

    @Test
    fun `a passkey that is no longer held locally is no longer matching before any verification or fetch`() =
        runTest {
            whenever { passkeyCandidatesProvider.passkeyById(RESOURCE_ID) }.thenReturn(null)

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(NoLongerMatching)

            verifyNoInteractions(callerVerifier, secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `a passkey of another relying party is no longer matching before any verification or fetch`() =
        runTest {
            assertThat(signer.sign(RESOURCE_ID, getRequest(rpId = "other.com"), null, NATIVE_APP)).isEqualTo(NoLongerMatching)

            verifyNoInteractions(callerVerifier, secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `the relying party id is re-matched lower-cased`() =
        runTest {
            assertThat(signer.sign(RESOURCE_ID, getRequest(rpId = "Example.COM"), null, BROWSER)).isInstanceOf(Signed::class.java)
        }

    @Test
    fun `a passkey outside the allowed credentials is no longer matching`() =
        runTest {
            val request = getRequest(allowedCredentialIds = listOf(OTHER_CREDENTIAL_ID_BASE64URL))

            assertThat(signer.sign(RESOURCE_ID, request, null, BROWSER)).isEqualTo(NoLongerMatching)

            verifyNoInteractions(callerVerifier, secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `a passkey among the allowed credentials is signed, padded ids included`() =
        runTest {
            val request = getRequest(allowedCredentialIds = listOf(OTHER_CREDENTIAL_ID_BASE64URL, "$CREDENTIAL_ID_BASE64URL="))

            assertThat(signer.sign(RESOURCE_ID, request, null, BROWSER)).isInstanceOf(Signed::class.java)
        }

    @Test
    fun `a native caller refused for the relying party is refused as not allowed after the re-match and before the fetch`() =
        runTest {
            whenever { callerVerifier.isAllowed(RP_ID, NATIVE_APP) }.thenReturn(false)

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, NATIVE_APP)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))

            verify(passkeyCandidatesProvider).passkeyById(RESOURCE_ID)
            verifyNoInteractions(secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `a secret that cannot be fetched is refused with the fetch failure`() =
        runTest {
            stubDecryptedSecret(FetchFailure())

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_FETCH_FAILURE))
        }

    @Test
    fun `a secret that cannot be decrypted is refused with the decryption failure`() =
        runTest {
            stubDecryptedSecret(DecryptionFailure())

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_DECRYPTION_FAILURE))
        }

    @Test
    fun `a secret fetch without a valid session is refused with the fetch failure`() =
        runTest {
            stubDecryptedSecret(Unauthorized())

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_FETCH_FAILURE))
        }

    @Test
    fun `the secret is fetched for the resource of the passkey`() =
        runTest {
            signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)

            verify(secretPropertiesActionsInteractorFactory).create(passkey().resource)
        }

    @Test
    fun `a secret bound to another relying party or to another user name is refused with the validation failure`() =
        runTest {
            listOf(secretJson(rpId = "other.com"), secretJson(username = "bob"), secretJson(username = "")).forEach { secret ->
                stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secret)))

                assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
            }
        }

    @Test
    fun `a secret bound to another credential id is refused with the validation failure`() =
        runTest {
            val secret = SecretJsonModel(secretJson(credentialId = OTHER_CREDENTIAL_ID_BASE64URL))
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, secret))

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
        }

    @Test
    fun `a secret with an unsupported algorithm is refused with the validation failure`() =
        runTest {
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secretJson(algorithm = RS256))))

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
        }

    @Test
    fun `a secret naming its algorithm as a string is refused with the validation failure`() =
        runTest {
            listOf("ES256", "-7").forEach { algorithm ->
                val secret = JsonParser.parseString(secretJson()).asJsonObject
                secret["passkey"].asJsonObject.addProperty("algorithm", algorithm)
                stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secret.toString())))

                assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
            }
        }

    @Test
    fun `a secret of another resource type is refused with the validation failure`() =
        runTest {
            val secret = JsonParser.parseString(secretJson()).asJsonObject
            secret.addProperty("resource_type_slug", "v5-default")
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secret.toString())))

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
        }

    @Test
    fun `a secret without content is refused with the validation failure`() =
        runTest {
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(null)))

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
        }

    @Test
    fun `a secret whose relying party id differs from the uri host only by case is refused with the validation failure`() =
        runTest {
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secretJson(rpId = "Example.com"))))

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
        }

    @Test
    fun `a passkey whose relying party id is not lower-case is no longer matching before any verification or fetch`() =
        runTest {
            whenever { passkeyCandidatesProvider.passkeyById(RESOURCE_ID) }.thenReturn(passkey(relyingPartyId = "Example.com"))

            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(NoLongerMatching)

            verifyNoInteractions(callerVerifier, secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `the user handle of the response comes from the metadata`() =
        runTest {
            whenever { passkeyCandidatesProvider.passkeyById(RESOURCE_ID) }
                .thenReturn(passkey(userHandle = OTHER_USER_HANDLE))

            val response = signedResponse(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER))

            assertThat(response["response"].asJsonObject["userHandle"].asString).isEqualTo(OTHER_USER_HANDLE)
        }

    @Test
    fun `a secret carrying members the client does not know is still signed with the user handle of the metadata`() =
        runTest {
            val secretMembers = JsonParser.parseString(secretJson()).asJsonObject
            secretMembers.addProperty("large_blob", "x")
            secretMembers["passkey"].asJsonObject.addProperty("user_handle", OTHER_USER_HANDLE)
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secretMembers.toString())))

            val response = signedResponse(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER))

            assertThat(response["response"].asJsonObject["userHandle"].asString).isEqualTo(USER_HANDLE)
        }

    @Test
    fun `a signed assertion carries the credential id, the user handle unchanged, flags 0x1D and a zero counter`() =
        runTest {
            val response = signedResponse(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER))

            val assertionResponse = response["response"].asJsonObject
            val authenticatorData = decodeBase64Url(assertionResponse["authenticatorData"].asString)
            val clientData = clientData(response)
            assertThat(response["id"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
            assertThat(response["rawId"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
            assertThat(assertionResponse["userHandle"].asString).isEqualTo(USER_HANDLE)
            assertThat(authenticatorData).hasLength(37)
            assertThat(authenticatorData.copyOfRange(0, 32)).isEqualTo(RP_ID.toByteArray().sha256())
            assertThat(authenticatorData[32]).isEqualTo(ASSERTION_FLAGS)
            assertThat(authenticatorData.copyOfRange(33, 37)).isEqualTo(ByteArray(4))
            assertThat(clientData["type"].asString).isEqualTo("webauthn.get")
            assertThat(clientData["challenge"].asString).isEqualTo(CHALLENGE)
            assertThat(clientData["origin"].asString).isEqualTo(BROWSER_ORIGIN)
            assertThat(clientData.has("androidPackageName")).isFalse()
            assertThat(verifies(response, decodeBase64Url(assertionResponse["clientDataJSON"].asString).sha256())).isTrue()
        }

    @Test
    fun `a browser supplied client data hash is signed and the app client data is returned as a placeholder`() =
        runTest {
            val suppliedHash = ByteArray(32) { 9 }

            val response = signedResponse(signer.sign(RESOURCE_ID, getRequest(), suppliedHash, BROWSER))

            val ownClientDataHash = decodeBase64Url(response["response"].asJsonObject["clientDataJSON"].asString).sha256()
            assertThat(verifies(response, suppliedHash)).isTrue()
            assertThat(verifies(response, ownClientDataHash)).isFalse()
        }

    @Test
    fun `a native caller gets client data with its package name and a hash it supplies is ignored`() =
        runTest {
            val suppliedHash = ByteArray(32) { 9 }

            val response = signedResponse(signer.sign(RESOURCE_ID, getRequest(), suppliedHash, NATIVE_APP))

            val clientData = clientData(response)
            val ownClientDataHash = decodeBase64Url(response["response"].asJsonObject["clientDataJSON"].asString).sha256()
            assertThat(clientData["origin"].asString).isEqualTo(NATIVE_APP.caller.origin)
            assertThat(clientData["androidPackageName"].asString).isEqualTo(NATIVE_PACKAGE)
            assertThat(verifies(response, ownClientDataHash)).isTrue()
            assertThat(verifies(response, suppliedHash)).isFalse()
            verify(callerVerifier).isAllowed(RP_ID, NATIVE_APP)
        }

    @Test
    fun `a secret without hmac credentials is signed`() =
        runTest {
            val secret = JsonParser.parseString(secretJson()).asJsonObject

            assertThat(secret["passkey"].asJsonObject.has("hmac_credentials")).isFalse()
            assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isInstanceOf(Signed::class.java)
        }

    @Test
    fun `a secret carrying hmac credentials is accepted and signed without a prf result`() =
        runTest {
            val secret = SecretJsonModel(secretJson(hmacCredentials = hmacCredentials()))
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, secret))

            val response = signedResponse(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER))

            assertThat(response["clientExtensionResults"].asJsonObject.keySet()).isEmpty()
        }

    @Test
    fun `a secret whose hmac credentials are not hmac-sha256 with two 32 byte seeds is refused with the validation failure`() =
        runTest {
            val invalidCredentials =
                listOf(
                    hmacCredentials(algorithm = "hmac-sha512"),
                    hmacCredentials(credWithUv = ByteArray(31).toBase64Url()),
                    hmacCredentials(credWithoutUv = ByteArray(33).toBase64Url()),
                )

            invalidCredentials.forEach { credentials ->
                val secret = SecretJsonModel(secretJson(hmacCredentials = credentials))
                stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, secret))

                assertThat(signer.sign(RESOURCE_ID, getRequest(), null, BROWSER)).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
            }
        }

    @Test
    fun `a prf seed handed over by the validator is wiped right after signing`() =
        runTest {
            val seed = ByteArray(32) { 1 }
            val validator =
                mock<PasskeySecretValidator> {
                    on { validate(any(), any(), any(), any()) } doReturn Valid(keyPair.private, seed)
                }

            val assertion = signer(validator).sign(RESOURCE_ID, getRequest(), null, BROWSER)

            assertThat(assertion).isInstanceOf(Signed::class.java)
            assertThat(seed).isEqualTo(ByteArray(32))
        }

    @Test
    fun `a prf input is answered with the output of the seed stored with user verification`() =
        runTest {
            stubSecretWithSeeds()

            val response = signedResponse(signer.sign(RESOURCE_ID, getRequest(extensions = prfExtension()), null, BROWSER))

            assertThat(response["clientExtensionResults"].asJsonObject.toString())
                .isEqualTo("""{"prf":{"results":{"first":"$PRF_OUTPUT"}}}""")
        }

    @Test
    fun `two prf inputs are answered with two outputs`() =
        runTest {
            stubSecretWithSeeds()
            val request = getRequest(extensions = prfExtension(second = SECOND_PRF_INPUT))

            val response = signedResponse(signer.sign(RESOURCE_ID, request, null, BROWSER))

            assertThat(response["clientExtensionResults"].asJsonObject.toString())
                .isEqualTo("""{"prf":{"results":{"first":"$PRF_OUTPUT","second":"$SECOND_PRF_OUTPUT"}}}""")
        }

    @Test
    fun `the evalByCredential entry of the signed passkey wins over eval, padded keys included`() =
        runTest {
            stubSecretWithSeeds()
            val request =
                getRequest(
                    allowedCredentialIds = listOf(CREDENTIAL_ID_BASE64URL, OTHER_CREDENTIAL_ID_BASE64URL),
                    extensions = prfExtension(evalByCredential = mapOf("$CREDENTIAL_ID_BASE64URL=" to OTHER_PRF_INPUT)),
                )

            val response = signedResponse(signer.sign(RESOURCE_ID, request, null, BROWSER))

            assertThat(prfResult(response).toString()).isEqualTo("""{"results":{"first":"$OTHER_PRF_OUTPUT"}}""")
        }

    @Test
    fun `an evalByCredential entry of another passkey leaves eval as the input`() =
        runTest {
            stubSecretWithSeeds()
            val request =
                getRequest(
                    allowedCredentialIds = listOf(CREDENTIAL_ID_BASE64URL, OTHER_CREDENTIAL_ID_BASE64URL),
                    extensions = prfExtension(evalByCredential = mapOf(OTHER_CREDENTIAL_ID_BASE64URL to OTHER_PRF_INPUT)),
                )

            val response = signedResponse(signer.sign(RESOURCE_ID, request, null, BROWSER))

            assertThat(prfResult(response).toString()).isEqualTo("""{"results":{"first":"$PRF_OUTPUT"}}""")
        }

    @Test
    fun `a prf request with no input for the signed passkey is answered with an empty prf member`() =
        runTest {
            stubSecretWithSeeds()
            val request =
                getRequest(
                    allowedCredentialIds = listOf(CREDENTIAL_ID_BASE64URL, OTHER_CREDENTIAL_ID_BASE64URL),
                    extensions = prfExtension(eval = null, evalByCredential = mapOf(OTHER_CREDENTIAL_ID_BASE64URL to OTHER_PRF_INPUT)),
                )

            val response = signedResponse(signer.sign(RESOURCE_ID, request, null, BROWSER))

            assertThat(response["clientExtensionResults"].asJsonObject.toString()).isEqualTo("""{"prf":{}}""")
        }

    @Test
    fun `a prf request for a passkey without seeds is signed and answered with an empty prf result`() =
        runTest {
            val response = signedResponse(signer.sign(RESOURCE_ID, getRequest(extensions = prfExtension()), null, BROWSER))

            val ownClientDataHash = decodeBase64Url(response["response"].asJsonObject["clientDataJSON"].asString).sha256()
            assertThat(response["clientExtensionResults"].asJsonObject.toString()).isEqualTo("""{"prf":{}}""")
            assertThat(verifies(response, ownClientDataHash)).isTrue()
        }

    @Test
    fun `a request without prf evaluates nothing even when the secret has seeds`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()
            stubSecretWithSeeds()

            val response = signedResponse(signer(get<PasskeySecretValidator>(), evaluator).sign(RESOURCE_ID, getRequest(), null, BROWSER))

            assertThat(response["clientExtensionResults"].asJsonObject.keySet()).isEmpty()
            verifyNoInteractions(evaluator)
        }

    @Test
    fun `evalByCredential without allowed credentials is refused as not supported before the secret is fetched`() =
        runTest {
            val request = getRequest(extensions = prfExtension(evalByCredential = mapOf(CREDENTIAL_ID_BASE64URL to OTHER_PRF_INPUT)))

            assertThat(signer.sign(RESOURCE_ID, request, null, BROWSER)).isEqualTo(Refused(PRF_REQUEST_NOT_SUPPORTED))

            verifyNoInteractions(secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `a prf input that cannot be read is refused as invalid before the secret is fetched`() =
        runTest {
            val request = getRequest(extensions = prfExtension(eval = "***"))

            assertThat(signer.sign(RESOURCE_ID, request, null, BROWSER)).isEqualTo(Refused(PRF_REQUEST_INVALID))

            verifyNoInteractions(secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `an evalByCredential key outside the allowed credentials is refused as invalid before the secret is fetched`() =
        runTest {
            val request =
                getRequest(
                    allowedCredentialIds = listOf(CREDENTIAL_ID_BASE64URL),
                    extensions = prfExtension(evalByCredential = mapOf(OTHER_CREDENTIAL_ID_BASE64URL to OTHER_PRF_INPUT)),
                )

            assertThat(signer.sign(RESOURCE_ID, request, null, BROWSER)).isEqualTo(Refused(PRF_REQUEST_INVALID))

            verifyNoInteractions(secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `a caller refused for the relying party is refused as not allowed even with an invalid prf input`() =
        runTest {
            whenever { callerVerifier.isAllowed(RP_ID, NATIVE_APP) }.thenReturn(false)
            val request = getRequest(extensions = prfExtension(eval = "***"))

            assertThat(signer.sign(RESOURCE_ID, request, null, NATIVE_APP)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))
        }

    @Test
    fun `no prf output is computed for a secret that fails validation`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()
            val secret = SecretJsonModel(secretJson(rpId = "other.com", hmacCredentials = hmacCredentials()))
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, secret))

            val assertion =
                signer(get<PasskeySecretValidator>(), evaluator).sign(RESOURCE_ID, getRequest(extensions = prfExtension()), null, BROWSER)

            assertThat(assertion).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
            verifyNoInteractions(evaluator)
        }

    @Test
    fun `an evaluation that throws refuses the sign in and the seed is still wiped`() =
        runTest {
            val seed = ByteArray(32) { 1 }
            val validator =
                mock<PasskeySecretValidator> {
                    on { validate(any(), any(), any(), any()) } doReturn Valid(keyPair.private, seed)
                }
            val evaluator = mock<PasskeyPrfEvaluator>()
            whenever(evaluator.evaluate(any<ByteArray>(), any<PasskeyPrfValues>()))
                .thenThrow(IllegalArgumentException("PRF seed must be 32 bytes"))

            val assertion = signer(validator, evaluator).sign(RESOURCE_ID, getRequest(extensions = prfExtension()), null, BROWSER)

            assertThat(assertion).isEqualTo(Refused(SECRET_VALIDATION_FAILURE))
            assertThat(seed).isEqualTo(ByteArray(32))
        }

    @Test
    fun `the prf results are wiped once the response is built`() =
        runTest {
            val results = PasskeyPrfValues(ByteArray(32) { 5 }, ByteArray(32) { 6 })
            val evaluator = mock<PasskeyPrfEvaluator>()
            whenever(evaluator.evaluate(any<ByteArray>(), any<PasskeyPrfValues>())).thenReturn(results)
            stubSecretWithSeeds()

            val assertion =
                signer(get<PasskeySecretValidator>(), evaluator).sign(RESOURCE_ID, getRequest(extensions = prfExtension()), null, BROWSER)

            val returned = prfResult(signedResponse(assertion))["results"].asJsonObject
            assertThat(returned["first"].asString).isEqualTo(ByteArray(32) { 5 }.toBase64Url())
            assertThat(returned["second"].asString).isEqualTo(ByteArray(32) { 6 }.toBase64Url())
            assertThat(results.first).isEqualTo(ByteArray(32))
            assertThat(results.second).isEqualTo(ByteArray(32))
        }

    private fun signer(
        passkeySecretValidator: PasskeySecretValidator,
        passkeyPrfEvaluator: PasskeyPrfEvaluator = get<PasskeyPrfEvaluator>(),
    ) = PasskeyAssertionSigner(
        isPasskeyProviderEnabledUseCase = isPasskeyProviderEnabledUseCase,
        passkeyRequestOptionsParser = get<PasskeyRequestOptionsParser>(),
        passkeyCandidatesProvider = passkeyCandidatesProvider,
        passkeyMatcher = PasskeyMatcher(),
        callerVerifier = callerVerifier,
        secretPropertiesActionsInteractorFactory = secretPropertiesActionsInteractorFactory,
        passkeySecretValidator = passkeySecretValidator,
        assertionResponseBuilder = get<AssertionResponseBuilder>(),
        passkeyPrfEvaluator = passkeyPrfEvaluator,
    )

    private fun stubSecretWithSeeds() {
        val secret = SecretJsonModel(secretJson(hmacCredentials = hmacCredentials()))
        stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, secret))
    }

    private fun prfResult(response: JsonObject): JsonObject = response["clientExtensionResults"].asJsonObject["prf"].asJsonObject

    private fun stubDecryptedSecret(result: SecretPropertyActionResult<SecretJsonModel>) {
        whenever { secretPropertiesActionsInteractor.provideDecryptedSecret() }.thenReturn(flowOf(result))
    }

    private fun signedResponse(assertion: PasskeyAssertion): JsonObject =
        JsonParser.parseString((assertion as Signed).responseJson).asJsonObject

    private fun clientData(response: JsonObject): JsonObject {
        val encodedClientData = response["response"].asJsonObject["clientDataJSON"].asString
        return JsonParser.parseString(String(decodeBase64Url(encodedClientData), Charsets.UTF_8)).asJsonObject
    }

    private fun verifies(
        response: JsonObject,
        clientDataHash: ByteArray,
    ): Boolean {
        val assertionResponse = response["response"].asJsonObject
        return Signature.getInstance("SHA256withECDSA").run {
            initVerify(keyPair.public)
            update(decodeBase64Url(assertionResponse["authenticatorData"].asString) + clientDataHash)
            verify(decodeBase64Url(assertionResponse["signature"].asString))
        }
    }

    private fun passkey(
        relyingPartyId: String = RP_ID,
        userHandle: String = USER_HANDLE,
    ): PasskeyCandidate =
        PasskeyCandidate(
            resource =
                ResourceUiModel(
                    resourceId = RESOURCE_ID,
                    resourceTypeId = "resource-type-id",
                    slug = V5Passkey.slug,
                    folderId = null,
                    permission = ResourcePermission.READ,
                    favouriteId = null,
                    modified = MODIFIED,
                    expiry = null,
                    metadataKeyId = null,
                    metadataKeyType = null,
                    metadataJsonModel = MetadataJsonModel(passkeyMetadata(relyingPartyId, userHandle)),
                ),
            name = "Example",
            rpId = relyingPartyId,
            credentialId = CREDENTIAL_ID_BASE64URL,
            userName = "alice",
            userHandle = userHandle,
        )

    private fun passkeyMetadata(
        relyingPartyId: String,
        userHandle: String,
    ): String =
        JsonObject()
            .apply {
                addProperty("object_type", "PASSBOLT_RESOURCE_METADATA")
                addProperty("name", "Example")
                addProperty("username", "alice")
                add("uris", JsonArray().apply { add("https://$relyingPartyId") })
                add(
                    "passkey",
                    JsonObject().apply {
                        addProperty("rp_id", relyingPartyId)
                        addProperty("credential_id", CREDENTIAL_ID_BASE64URL)
                        addProperty("user_handle", userHandle)
                        addProperty("prf_support", true)
                    },
                )
            }.toString()

    private fun secretJson(
        username: String = "alice",
        rpId: String = RP_ID,
        credentialId: String = CREDENTIAL_ID_BASE64URL,
        algorithm: Int = ES256,
        hmacCredentials: JsonObject? = null,
    ): String =
        JsonObject()
            .apply {
                addProperty("object_type", "PASSBOLT_SECRET_DATA")
                addProperty("resource_type_id", "resource-type-id")
                addProperty("resource_type_slug", "v5-passkey")
                addProperty("username", username)
                add(
                    "passkey",
                    JsonObject().apply {
                        addProperty("rp_id", rpId)
                        addProperty("credential_id", credentialId)
                        addProperty("algorithm", algorithm)
                        addProperty("private_key", pkcs8PrivateKeyBase64Url)
                        hmacCredentials?.let { add("hmac_credentials", it) }
                    },
                )
            }.toString()

    private fun prfExtension(
        eval: String? = PRF_INPUT,
        second: String? = null,
        evalByCredential: Map<String, String> = emptyMap(),
    ): JsonObject =
        JsonObject().apply {
            add(
                "prf",
                JsonObject().apply {
                    eval?.let { add("eval", prfValues(it, second)) }
                    if (evalByCredential.isNotEmpty()) {
                        add("evalByCredential", prfValuesByCredential(evalByCredential))
                    }
                },
            )
        }

    private fun prfValuesByCredential(evalByCredential: Map<String, String>): JsonObject =
        JsonObject().apply {
            evalByCredential.forEach { (credentialId, first) -> add(credentialId, prfValues(first, null)) }
        }

    private fun prfValues(
        first: String,
        second: String?,
    ): JsonObject =
        JsonObject().apply {
            addProperty("first", first)
            second?.let { addProperty("second", it) }
        }

    private fun getRequest(
        rpId: String? = RP_ID,
        allowedCredentialIds: List<String> = emptyList(),
        extensions: JsonObject? = null,
    ): String =
        JsonObject()
            .apply {
                extensions?.let { add("extensions", it) }
                rpId?.let { addProperty("rpId", it) }
                addProperty("challenge", CHALLENGE_PADDED)
                add(
                    "allowCredentials",
                    JsonArray().apply {
                        allowedCredentialIds.forEach { id ->
                            add(
                                JsonObject().apply {
                                    addProperty("type", "public-key")
                                    addProperty("id", id)
                                },
                            )
                        }
                    },
                )
            }.toString()

    private companion object {
        private const val RP_ID = "example.com"
        private const val USER_HANDLE = "dXNlci1oYW5kbGU"
        private const val OTHER_USER_HANDLE = "b3RoZXItaGFuZGxl"
        private const val ES256 = -7
        private const val RS256 = -257
        private const val CHALLENGE_PADDED = "AAECAw=="
        private const val CHALLENGE = "AAECAw"
        private const val BROWSER_ORIGIN = "https://example.com"
        private const val NATIVE_PACKAGE = "com.example.app"
        private const val ASSERTION_FLAGS: Byte = 0x1D
        private const val PRF_INPUT = "cHJmLWlucHV0"
        private const val SECOND_PRF_INPUT = "cHJmLWlucHV0LTI"
        private const val OTHER_PRF_INPUT = "b3RoZXItaW5wdXQ"
        private const val PRF_OUTPUT = "U4W7RExfYxdzF-bq9-lvEC5v0KkvhVeYEZpDhcSHoVI"
        private const val SECOND_PRF_OUTPUT = "E2HAaCLTpZ5oAMU_EcffsCMVneX3uYcXJVfz5UL5csg"
        private const val OTHER_PRF_OUTPUT = "t1zAI6yYJiGwEi3O9siG2bwZr2OgL5sDUi4IgdLgHek"
        private const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        private val MODIFIED: ZonedDateTime = ZonedDateTime.parse("2026-10-27T10:00:00Z")
        private val CREDENTIAL_ID_BASE64URL = ByteArray(32) { it.toByte() }.toBase64Url()
        private val OTHER_CREDENTIAL_ID_BASE64URL = ByteArray(32) { (it + 1).toByte() }.toBase64Url()
        private val BROWSER = CallerIdentity(Browser(BROWSER_ORIGIN), listOf(FINGERPRINT))
        private val NATIVE_APP = CallerIdentity(NativeApp(NATIVE_PACKAGE, "apk-key-hash"), listOf(FINGERPRINT))
    }
}

private fun hmacCredentials(
    algorithm: String = "hmac-sha256",
    credWithUv: String = ByteArray(32) { 2 }.toBase64Url(),
    credWithoutUv: String = ByteArray(32) { 3 }.toBase64Url(),
): JsonObject =
    JsonObject().apply {
        addProperty("algorithm", algorithm)
        addProperty("cred_with_uv", credWithUv)
        addProperty("cred_without_uv", credWithoutUv)
    }

private fun p256KeyPair(): KeyPair =
    KeyPairGenerator
        .getInstance("EC")
        .apply { initialize(ECGenParameterSpec("secp256r1")) }
        .generateKeyPair()
