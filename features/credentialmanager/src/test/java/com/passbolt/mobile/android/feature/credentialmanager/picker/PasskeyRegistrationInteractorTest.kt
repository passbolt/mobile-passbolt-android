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
import com.passbolt.mobile.android.core.webauthn.PassboltAaguid
import com.passbolt.mobile.android.core.webauthn.PasskeyCreationOptionsParser
import com.passbolt.mobile.android.core.webauthn.PasskeyKeyMaterialGenerator
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfEvaluator
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfValues
import com.passbolt.mobile.android.core.webauthn.PasskeySecretEncoder
import com.passbolt.mobile.android.core.webauthn.RegistrationResponseBuilder
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.core.webauthn.decodeBase64Url
import com.passbolt.mobile.android.core.webauthn.sha256
import com.passbolt.mobile.android.core.webauthn.toBase64Url
import com.passbolt.mobile.android.core.webauthn.webAuthnModule
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.CannotCreateWithCurrentConfig
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.CryptoFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Failure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.FetchFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.JsonSchemaValidationFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyDeleted
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyModified
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyVerificationFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.PermissionsDrifted
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.ShareFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.SimulateShareFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Success
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Unauthorized
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionsInteractor
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.CallerVerifier
import com.passbolt.mobile.android.feature.credentialmanager.OwnServerMatcher
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.ALGORITHM_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.OWN_SERVER_REFUSED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_ALREADY_EXISTS
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_INVALID
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MalformedRequest
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.TypeNoLongerOffered
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.serializers.jsonschema.SchemaEntity
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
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
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.spec.ECGenParameterSpec

class PasskeyRegistrationInteractorTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnModule, jsonModelModule)
        }

    private val callerVerifier = mock<CallerVerifier>()
    private val ownServerMatcher = mock<OwnServerMatcher>()
    private val passkeyCandidatesProvider = mock<PasskeyCandidatesProvider>()
    private val resourceAccessInteractor = mock<ResourceAccessInteractor>()
    private val passkeyKeyMaterialGenerator = mock<PasskeyKeyMaterialGenerator>()
    private val resourceCreateActionsInteractor = mock<ResourceCreateActionsInteractor>()

    private val keyPair = p256KeyPair()
    private val pkcs8PrivateKey: ByteArray = keyPair.private.encoded
    private val pkcs8PrivateKeyBase64Url = pkcs8PrivateKey.toBase64Url()
    private val credWithUv = ByteArray(32) { (it + 1).toByte() }
    private val credWithUvBase64Url = credWithUv.toBase64Url()
    private val credWithoutUv = ByteArray(32) { (it + 101).toByte() }
    private val credWithoutUvBase64Url = credWithoutUv.toBase64Url()

    private val interactor by lazy { interactor(get<PasskeyPrfEvaluator>()) }

    private fun interactor(passkeyPrfEvaluator: PasskeyPrfEvaluator) =
        PasskeyRegistrationInteractor(
            passkeyCreationOptionsParser = get<PasskeyCreationOptionsParser>(),
            callerVerifier = callerVerifier,
            ownServerMatcher = ownServerMatcher,
            passkeyCandidatesProvider = passkeyCandidatesProvider,
            resourceAccessInteractor = resourceAccessInteractor,
            passkeyKeyMaterialGenerator = passkeyKeyMaterialGenerator,
            passkeySecretEncoder = get<PasskeySecretEncoder>(),
            resourceCreateActionsInteractor = resourceCreateActionsInteractor,
            registrationResponseBuilder = get<RegistrationResponseBuilder>(),
            passkeyPrfEvaluator = passkeyPrfEvaluator,
        )

    @Before
    fun setUp() {
        wheneverBlocking { callerVerifier.isAllowed(any(), any()) }.thenReturn(true)
        whenever(ownServerMatcher.matches(any())).thenReturn(false)
        wheneverBlocking { passkeyCandidatesProvider.passkeysMatching(any()) }.thenReturn(emptyList())
        wheneverBlocking { resourceAccessInteractor.canCreateV5Resource(null) }.thenReturn(true)
        whenever(passkeyKeyMaterialGenerator.generateKeyPair())
            .thenReturn(KeyPair(keyPair.public, RecordingPrivateKey(pkcs8PrivateKey)))
        whenever(passkeyKeyMaterialGenerator.generateCredentialId()).thenReturn(CREDENTIAL_ID.copyOf())
        whenever(passkeyKeyMaterialGenerator.generateHmacSeed()).thenReturn(credWithUv, credWithoutUv)
        wheneverBlocking { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
            .thenReturn(flowOf(Success(RESOURCE_ID, RP_NAME)))
    }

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
            assertThat(createdMetadata().rpId).isEqualTo("login.example.com")
            verify(callerVerifier).isAllowed("login.example.com", browser)
        }

    @Test
    fun `a request that accepts no ES256 is refused before the caller is verified`() =
        runTest {
            val registration = interactor.register(creationRequest(algorithms = listOf(RS256)), BROWSER)

            assertThat(registration).isEqualTo(Refused(ALGORITHM_NOT_SUPPORTED))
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
    fun `a native caller refused by asset links is refused before the own host rule`() =
        runTest {
            wheneverBlocking { callerVerifier.isAllowed(RP_ID, NATIVE_APP) }.thenReturn(false)

            assertThat(interactor.register(creationRequest(), NATIVE_APP)).isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))

            verifyNoInteractions(
                ownServerMatcher,
                passkeyCandidatesProvider,
                resourceAccessInteractor,
                passkeyKeyMaterialGenerator,
                resourceCreateActionsInteractor,
            )
        }

    @Test
    fun `a relying party equal to the selected account host is refused before the excluded credentials are checked`() =
        runTest {
            whenever(ownServerMatcher.matches(RP_ID)).thenReturn(true)

            val registration = interactor.register(creationRequest(), BROWSER)

            assertThat(registration).isEqualTo(Refused(OWN_SERVER_REFUSED))
            verifyNoInteractions(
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
            wheneverBlocking { passkeyCandidatesProvider.passkeysMatching(criteria) }.thenReturn(listOf(DEFAULT_PASSKEY))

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
            wheneverBlocking { resourceAccessInteractor.canCreateV5Resource(null) }.thenReturn(false)

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(Refused(PASSKEY_SAVE_FAILED))

            verifyNoInteractions(passkeyKeyMaterialGenerator, resourceCreateActionsInteractor)
        }

    @Test
    fun `every creation outcome but success and a withdrawn type is a save failure with no response`() =
        runTest {
            creationFailures().forEach { failure ->
                wheneverBlocking { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                    .thenReturn(flowOf(failure))

                assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(Refused(PASSKEY_SAVE_FAILED))
            }
        }

    @Test
    fun `a passkey type the server no longer offers is reported as no longer offered with no response`() =
        runTest {
            wheneverBlocking { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                .thenReturn(flowOf(CannotCreateWithCurrentConfig))

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(TypeNoLongerOffered)
        }

    @Test
    fun `a passkey is created at the root with exactly the name, the username, one uri and the binding fields`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            val metadata = createdMetadata()
            assertThat(metadata.name).isEqualTo(RP_NAME)
            assertThat(metadata.username).isEqualTo(USER_NAME)
            assertThat(metadata.uris).containsExactly("https://example.com")
            assertThat(metadata.rpId).isEqualTo(RP_ID)
            assertThat(metadata.credentialId).isEqualTo(CREDENTIAL_ID_BASE64URL)
            assertThat(metadata.userHandle).isEqualTo(USER_HANDLE)
            assertThat(metadata.prfSupport).isTrue()
            assertThat(JsonParser.parseString(requireNotNull(metadata.json)).asJsonObject.keySet())
                .containsExactly("name", "username", "uris", "rp_id", "credential_id", "user_handle", "prf_support")
        }

    @Test
    fun `the secret carries exactly the members of the shared structure, bound to the metadata`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            val secret = createdSecretMembers()
            assertThat(secret.keySet())
                .containsExactly(
                    "object_type",
                    "resource_type_slug",
                    "rp_id",
                    "credential_id",
                    "algorithm",
                    "private_key",
                    "hmac_credentials",
                )
            assertThat(secret["object_type"].asString).isEqualTo("PASSBOLT_SECRET_DATA")
            assertThat(secret["resource_type_slug"].asString).isEqualTo("v5-passkey")
            assertThat(secret["rp_id"].asString).isEqualTo(RP_ID)
            assertThat(secret["credential_id"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
            assertThat(secret["private_key"].asString).isEqualTo(pkcs8PrivateKeyBase64Url)
        }

    @Test
    fun `the secret names its algorithm as the number -7`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            val algorithm = createdSecretMembers()["algorithm"].asJsonPrimitive
            assertThat(algorithm.isNumber).isTrue()
            assertThat(algorithm.asInt).isEqualTo(ES256)
        }

    @Test
    fun `two different 32 byte seeds are generated and stored as hmac-sha256 credentials for every new passkey`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            val hmacCredentials = createdSecretMembers()["hmac_credentials"].asJsonObject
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
                .containsExactly("name", "username", "uris", "rp_id", "credential_id", "user_handle", "prf_support")
        }

    @Test
    fun `a blank relying party name stores the relying party id as name`() =
        runTest {
            interactor.register(creationRequest(rpName = "   "), BROWSER)

            assertThat(createdMetadata().name).isEqualTo(RP_ID)
        }

    @Test
    fun `a mixed-case relying party id is stored in lower case in the uri, in the metadata and in the secret`() =
        runTest {
            val registration = interactor.register(creationRequest(rpId = "Example.COM"), BROWSER)

            assertThat(registration).isInstanceOf(Registered::class.java)
            assertThat(createdMetadata().uris).containsExactly("https://example.com")
            assertThat(createdMetadata().rpId).isEqualTo(RP_ID)
            assertThat(createdSecretMembers()["rp_id"].asString).isEqualTo(RP_ID)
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
    fun `a request that asks for prf without inputs is answered with enabled true after the credProps result`() =
        runTest {
            val registration = interactor.register(creationRequest(extensions = prfExtension(first = null)), BROWSER) as Registered

            assertThat(extensionResults(registration).toString()).isEqualTo("""{"credProps":{"rk":true},"prf":{"enabled":true}}""")
        }

    @Test
    fun `a prf input is answered with the output of the seed stored with user verification`() =
        runTest {
            val registration = interactor.register(creationRequest(extensions = prfExtension()), BROWSER) as Registered

            assertThat(extensionResults(registration)["prf"].asJsonObject.toString())
                .isEqualTo("""{"enabled":true,"results":{"first":"$PRF_OUTPUT"}}""")
            assertThat(createdSecretMembers()["hmac_credentials"].asJsonObject["cred_with_uv"].asString).isEqualTo(credWithUvBase64Url)
        }

    @Test
    fun `two prf inputs are answered with two outputs`() =
        runTest {
            val request = creationRequest(extensions = prfExtension(second = SECOND_PRF_INPUT))

            val registration = interactor.register(request, BROWSER) as Registered

            assertThat(extensionResults(registration)["prf"].asJsonObject.toString())
                .isEqualTo("""{"enabled":true,"results":{"first":"$PRF_OUTPUT","second":"$SECOND_PRF_OUTPUT"}}""")
        }

    @Test
    fun `a request without the prf extension gets no prf result and nothing is evaluated`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()

            val registration = interactor(evaluator).register(creationRequest(), BROWSER) as Registered

            assertThat(extensionResults(registration).toString()).isEqualTo("""{"credProps":{"rk":true}}""")
            verifyNoInteractions(evaluator)
        }

    @Test
    fun `a prf output is never computed when the resource cannot be saved`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()

            (creationFailures() + CannotCreateWithCurrentConfig).forEach { failure ->
                wheneverBlocking { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                    .thenReturn(flowOf(failure))

                assertThat(interactor(evaluator).register(creationRequest(extensions = prfExtension()), BROWSER))
                    .isNotInstanceOf(Registered::class.java)
            }
            verifyNoInteractions(evaluator)
        }

    @Test
    fun `the prf output is computed only after the resource was saved`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()
            whenever(evaluator.evaluate(any<ByteArray>(), any<PasskeyPrfValues>()))
                .thenReturn(PasskeyPrfValues(ByteArray(32) { 5 }, null))

            interactor(evaluator).register(creationRequest(extensions = prfExtension()), BROWSER)

            inOrder(resourceCreateActionsInteractor, evaluator) {
                verify(resourceCreateActionsInteractor).createGenericResource(any(), anyOrNull(), any(), any())
                verify(evaluator).evaluate(any<ByteArray>(), any<PasskeyPrfValues>())
            }
        }

    @Test
    fun `an evaluation that throws still returns the saved passkey, as prf enabled without results`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()
            whenever(evaluator.evaluate(any<ByteArray>(), any<PasskeyPrfValues>()))
                .thenThrow(IllegalArgumentException("PRF seed must be 32 bytes"))

            val registration = interactor(evaluator).register(creationRequest(extensions = prfExtension()), BROWSER) as Registered

            assertThat(extensionResults(registration)["prf"].asJsonObject.toString()).isEqualTo("""{"enabled":true}""")
            assertThat(credWithUv).isEqualTo(ByteArray(credWithUv.size))
        }

    @Test
    fun `the prf results are wiped once the response is built`() =
        runTest {
            val results = PasskeyPrfValues(ByteArray(32) { 5 }, ByteArray(32) { 6 })
            val evaluator = mock<PasskeyPrfEvaluator>()
            whenever(evaluator.evaluate(any<ByteArray>(), any<PasskeyPrfValues>())).thenReturn(results)

            val registration = interactor(evaluator).register(creationRequest(extensions = prfExtension()), BROWSER) as Registered

            val returned = extensionResults(registration)["prf"].asJsonObject["results"].asJsonObject
            assertThat(returned["first"].asString).isEqualTo(ByteArray(32) { 5 }.toBase64Url())
            assertThat(returned["second"].asString).isEqualTo(ByteArray(32) { 6 }.toBase64Url())
            assertThat(results.first).isEqualTo(ByteArray(32))
            assertThat(results.second).isEqualTo(ByteArray(32))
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
            wheneverBlocking { callerVerifier.isAllowed(RP_ID, NATIVE_APP) }.thenReturn(false)

            assertThat(interactor.register(creationRequest(extensions = prfExtension(first = "***")), NATIVE_APP))
                .isEqualTo(Refused(RELYING_PARTY_NOT_ALLOWED))
        }

    @Test
    fun `the pkcs8 bytes and both seeds are wiped by the end of the registration`() =
        runTest {
            interactor.register(creationRequest(), BROWSER)

            assertThat(pkcs8PrivateKey).isEqualTo(ByteArray(pkcs8PrivateKey.size))
            assertThat(credWithUv).isEqualTo(ByteArray(credWithUv.size))
            assertThat(credWithoutUv).isEqualTo(ByteArray(credWithoutUv.size))
            assertThat(createdSecret().privateKey).isEqualTo(pkcs8PrivateKeyBase64Url)
        }

    @Test
    fun `the pkcs8 bytes and both seeds are wiped when the resource cannot be saved`() =
        runTest {
            wheneverBlocking { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                .thenReturn(flowOf(JsonSchemaValidationFailure(SchemaEntity.SECRET)))

            assertThat(interactor.register(creationRequest(), BROWSER)).isEqualTo(Refused(PASSKEY_SAVE_FAILED))

            assertThat(pkcs8PrivateKey).isEqualTo(ByteArray(pkcs8PrivateKey.size))
            assertThat(credWithUv).isEqualTo(ByteArray(credWithUv.size))
            assertThat(credWithoutUv).isEqualTo(ByteArray(credWithoutUv.size))
        }

    private suspend fun createdMetadata(): MetadataJsonModel =
        argumentCaptor<MetadataJsonModel>().run {
            verify(resourceCreateActionsInteractor).createGenericResource(eq(V5Passkey), isNull(), capture(), any())
            firstValue
        }

    private suspend fun createdSecret(): SecretJsonModel =
        argumentCaptor<SecretJsonModel>().run {
            verify(resourceCreateActionsInteractor).createGenericResource(eq(V5Passkey), isNull(), any(), capture())
            firstValue
        }

    private suspend fun createdSecretMembers(): JsonObject = JsonParser.parseString(requireNotNull(createdSecret().json)).asJsonObject

    private fun clientData(registration: Registered): JsonObject {
        val response = JsonParser.parseString(registration.responseJson).asJsonObject
        val encodedClientData = response["response"].asJsonObject["clientDataJSON"].asString
        return JsonParser.parseString(String(decodeBase64Url(encodedClientData), Charsets.UTF_8)).asJsonObject
    }

    private fun creationFailures(): List<ResourceCreateActionResult> =
        listOf(
            Failure("server"),
            CryptoFailure("crypto"),
            JsonSchemaValidationFailure(SchemaEntity.SECRET),
            FetchFailure,
            Unauthorized,
            ShareFailure("share"),
            SimulateShareFailure("simulate"),
            PermissionsDrifted,
            MetadataKeyVerificationFailure,
            MetadataKeyModified(mock()),
            MetadataKeyDeleted(mock()),
        )

    private fun creationRequest(
        rpId: String? = RP_ID,
        rpName: String? = RP_NAME,
        userName: String? = USER_NAME,
        userDisplayName: String? = USER_DISPLAY_NAME,
        algorithms: List<Int> = listOf(ES256),
        excludedCredentialIds: List<String> = emptyList(),
        extensions: JsonObject? = null,
    ): String =
        JsonObject()
            .apply {
                add(
                    "rp",
                    JsonObject().apply {
                        rpId?.let { addProperty("id", it) }
                        rpName?.let { addProperty("name", it) }
                    },
                )
                add(
                    "user",
                    JsonObject().apply {
                        addProperty("id", USER_HANDLE)
                        userName?.let { addProperty("name", it) }
                        userDisplayName?.let { addProperty("displayName", it) }
                    },
                )
                addProperty("challenge", CHALLENGE_PADDED)
                add("pubKeyCredParams", JsonArray().apply { algorithms.forEach { add(publicKeyEntry("alg", it)) } })
                add("excludeCredentials", JsonArray().apply { excludedCredentialIds.forEach { add(publicKeyEntry("id", it)) } })
                extensions?.let { add("extensions", it) }
            }.toString()

    private fun prfExtension(
        first: String? = PRF_INPUT,
        second: String? = null,
    ): JsonObject =
        JsonObject().apply {
            add(
                "prf",
                JsonObject().apply {
                    first?.let {
                        add(
                            "eval",
                            JsonObject().apply {
                                addProperty("first", first)
                                second?.let { addProperty("second", second) }
                            },
                        )
                    }
                },
            )
        }

    private fun extensionResults(registration: Registered): JsonObject =
        JsonParser.parseString(registration.responseJson).asJsonObject["clientExtensionResults"].asJsonObject

    private fun publicKeyEntry(
        key: String,
        value: Any,
    ): JsonObject =
        JsonObject().apply {
            addProperty("type", "public-key")
            when (value) {
                is Int -> addProperty(key, value)
                else -> addProperty(key, value.toString())
            }
        }

    private fun p256KeyPair(): KeyPair =
        KeyPairGenerator
            .getInstance("EC")
            .apply { initialize(ECGenParameterSpec("secp256r1")) }
            .generateKeyPair()

    private class RecordingPrivateKey(
        private val encodedKey: ByteArray,
    ) : PrivateKey {
        override fun getAlgorithm() = "EC"

        override fun getFormat() = "PKCS#8"

        override fun getEncoded() = encodedKey
    }

    private companion object {
        private const val RP_ID = "example.com"
        private const val RP_NAME = "Example"
        private const val USER_NAME = "alice"
        private const val USER_DISPLAY_NAME = "Alice"
        private const val USER_HANDLE = "dXNlci0x"
        private const val CHALLENGE_PADDED = "AAECAw=="
        private const val CHALLENGE = "AAECAw"
        private const val BROWSER_ORIGIN = "https://example.com"
        private const val NATIVE_PACKAGE = "com.example.app"
        private const val EXCLUDED_CREDENTIAL_ID = "Y3JlZGVudGlhbC1hYg"
        private const val ES256 = -7
        private const val RS256 = -257
        private const val REGISTRATION_FLAGS: Byte = 0x5D
        private const val SEED_BASE64URL_LENGTH = 43
        private const val PRF_INPUT = "cHJmLWlucHV0"
        private const val SECOND_PRF_INPUT = "cHJmLWlucHV0LTI"
        private const val PRF_OUTPUT = "0SSGBNYRD46T-VvxflWuVJVwJRrrvKJXtTIZIZ-PEPU"
        private const val SECOND_PRF_OUTPUT = "oUnESncFpTLRcgS8KZCMcwQ8fxkREzHDIWe8PB1-CDQ"
        private const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        private val CREDENTIAL_ID = ByteArray(32) { it.toByte() }
        private val CREDENTIAL_ID_BASE64URL = CREDENTIAL_ID.toBase64Url()
        private val BROWSER = CallerIdentity(Browser(BROWSER_ORIGIN), listOf(FINGERPRINT))
        private val NATIVE_APP = CallerIdentity(NativeApp(NATIVE_PACKAGE, "apk-key-hash"), listOf(FINGERPRINT))
    }
}
