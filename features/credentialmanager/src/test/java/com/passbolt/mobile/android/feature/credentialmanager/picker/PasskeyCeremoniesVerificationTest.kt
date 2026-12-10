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
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.passbolt.mobile.android.commontest.urimatcher.TestPublicSuffixChecker
import com.passbolt.mobile.android.core.webauthn.AssertionResponseBuilder
import com.passbolt.mobile.android.core.webauthn.PasskeyCreationOptionsParser
import com.passbolt.mobile.android.core.webauthn.PasskeyKeyMaterialGenerator
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfEvaluator
import com.passbolt.mobile.android.core.webauthn.PasskeyRequestOptionsParser
import com.passbolt.mobile.android.core.webauthn.PasskeySecretEncoder
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidator
import com.passbolt.mobile.android.core.webauthn.RegistrationResponseBuilder
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.core.webauthn.decodeBase64Url
import com.passbolt.mobile.android.core.webauthn.toBase64Url
import com.passbolt.mobile.android.core.webauthn.webAuthnModule
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountDataUseCase
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Success
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor.Companion.JSON_SECRET_LABEL
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractorFactory
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.CallerVerifier
import com.passbolt.mobile.android.feature.credentialmanager.OwnServerMatcher
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestChecker
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyMatcher
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Signed
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.feature.credentialmanager.toPasskeyCandidate
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import com.webauthn4j.WebAuthnManager
import com.webauthn4j.credential.CredentialRecordImpl
import com.webauthn4j.data.AuthenticationData
import com.webauthn4j.data.AuthenticationParameters
import com.webauthn4j.data.PublicKeyCredentialParameters
import com.webauthn4j.data.PublicKeyCredentialType
import com.webauthn4j.data.RegistrationData
import com.webauthn4j.data.RegistrationParameters
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier
import com.webauthn4j.data.client.Origin
import com.webauthn4j.data.client.challenge.DefaultChallenge
import com.webauthn4j.server.ServerProperty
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
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.ZonedDateTime

class PasskeyCeremoniesVerificationTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnModule, jsonModelModule)
        }

    private val isPasskeyProviderEnabledUseCase = mock<IsPasskeyProviderEnabledUseCase>()
    private val callerVerifier = mock<CallerVerifier>()
    private val getSelectedAccountDataUseCase = mock<GetSelectedAccountDataUseCase>()
    private val passkeyCandidatesProvider = mock<PasskeyCandidatesProvider>()
    private val resourceAccessInteractor = mock<ResourceAccessInteractor>()
    private val resourceCreateActionsInteractor = mock<ResourceCreateActionsInteractor>()
    private val secretPropertiesActionsInteractorFactory = mock<SecretPropertiesActionsInteractorFactory>()
    private val secretPropertiesActionsInteractor = mock<SecretPropertiesActionsInteractor>()

    private val webAuthnManager = WebAuthnManager.createNonStrictWebAuthnManager()

    private val registrar by lazy {
        PasskeyRegistrationInteractor(
            isPasskeyProviderEnabledUseCase = isPasskeyProviderEnabledUseCase,
            passkeyCreationRequestChecker =
                PasskeyCreationRequestChecker(
                    get<PasskeyCreationOptionsParser>(),
                    TestPublicSuffixChecker(),
                    OwnServerMatcher(getSelectedAccountDataUseCase),
                ),
            callerVerifier = callerVerifier,
            passkeyCandidatesProvider = passkeyCandidatesProvider,
            resourceAccessInteractor = resourceAccessInteractor,
            passkeyKeyMaterialGenerator = get<PasskeyKeyMaterialGenerator>(),
            passkeySecretEncoder = get<PasskeySecretEncoder>(),
            resourceCreateActionsInteractor = resourceCreateActionsInteractor,
            registrationResponseBuilder = get<RegistrationResponseBuilder>(),
            passkeyPrfEvaluator = get<PasskeyPrfEvaluator>(),
        )
    }

    private val signer by lazy {
        PasskeyAssertionSigner(
            isPasskeyProviderEnabledUseCase = isPasskeyProviderEnabledUseCase,
            passkeyRequestOptionsParser = get<PasskeyRequestOptionsParser>(),
            passkeyCandidatesProvider = passkeyCandidatesProvider,
            passkeyMatcher = PasskeyMatcher(),
            callerVerifier = callerVerifier,
            secretPropertiesActionsInteractorFactory = secretPropertiesActionsInteractorFactory,
            passkeySecretValidator = get<PasskeySecretValidator>(),
            assertionResponseBuilder = get<AssertionResponseBuilder>(),
            passkeyPrfEvaluator = get<PasskeyPrfEvaluator>(),
        )
    }

    @Before
    fun setUp() {
        whenever { isPasskeyProviderEnabledUseCase.execute(Unit) }.thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = true))
        whenever { callerVerifier.isAllowed(any(), any()) }.thenReturn(true)
        whenever(getSelectedAccountDataUseCase.execute(Unit)).thenReturn(accountData())
        whenever { passkeyCandidatesProvider.passkeysMatching(any()) }.thenReturn(emptyList())
        whenever { resourceAccessInteractor.canCreateV5Resource(null) }.thenReturn(true)
        whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
            .thenReturn(flowOf(Success(RESOURCE_ID, RP_NAME)))
        whenever(secretPropertiesActionsInteractorFactory.create(any())).thenReturn(secretPropertiesActionsInteractor)
    }

    @Test
    fun `an assertion signed by the flow for a browser verifies with webauthn4j against the key the flow registered`() =
        runTest {
            val registration = registeredAndVerified(BROWSER)

            val authentication = signedAndVerified(registration, BROWSER, suppliedClientDataHash = null)

            val authenticatorData = authentication.authenticatorData!!
            assertThat(authentication.userHandle).isEqualTo(decodeBase64Url(USER_HANDLE))
            assertThat(authentication.credentialId).isEqualTo(registeredCredentialId(registration))
            assertThat(authenticatorData.isFlagUP).isTrue()
            assertThat(authenticatorData.isFlagUV).isTrue()
            assertThat(authenticatorData.isFlagBE).isTrue()
            assertThat(authenticatorData.isFlagBS).isTrue()
            assertThat(authenticatorData.isFlagAT).isFalse()
            assertThat(authenticatorData.signCount).isEqualTo(0L)
        }

    @Test
    fun `an assertion signed by the flow for a native app ignores its client data hash and verifies with webauthn4j`() =
        runTest {
            val registration = registeredAndVerified(NATIVE_APP)

            val authentication = signedAndVerified(registration, NATIVE_APP, suppliedClientDataHash = ByteArray(32) { 9 })

            assertThat(authentication.userHandle).isEqualTo(decodeBase64Url(USER_HANDLE))
            assertThat(authentication.collectedClientData!!.origin).isEqualTo(Origin.create(NATIVE_APP.caller.origin))
        }

    @Test
    fun `a prf input gives the same output at registration and at a later sign in with the stored secret`() =
        runTest {
            val extensions = """{"prf":{"eval":{"first":"cHJmLWlucHV0","second":"cHJmLWlucHV0LTI"}}}"""

            val registration = registrar.register(creationRequest(extensions), BROWSER) as Registered
            stubStoredPasskey()
            val credentialId = JsonParser.parseString(registration.responseJson).asJsonObject["id"].asString
            val assertion = signer.sign(RESOURCE_ID, getRequest(credentialId, extensions), null, BROWSER) as Signed

            val registeredPrf = prfExtensionResult(registration.responseJson)
            val signedPrf = prfExtensionResult(assertion.responseJson)
            val registeredResults = registeredPrf["results"].asJsonObject
            assertThat(registeredPrf["enabled"].asBoolean).isTrue()
            assertThat(decodeBase64Url(registeredResults["first"].asString)).hasLength(32)
            assertThat(decodeBase64Url(registeredResults["second"].asString)).hasLength(32)
            assertThat(registeredResults["first"].asString).isNotEqualTo(registeredResults["second"].asString)
            assertThat(signedPrf.keySet()).containsExactly("results")
            assertThat(signedPrf["results"].asJsonObject).isEqualTo(registeredResults)
        }

    private fun prfExtensionResult(responseJson: String): JsonObject =
        JsonParser
            .parseString(responseJson)
            .asJsonObject["clientExtensionResults"]
            .asJsonObject["prf"]
            .asJsonObject

    private suspend fun stubStoredPasskey() {
        val createdResource = createdResource()
        val storedSecret = storedSecret()
        whenever { passkeyCandidatesProvider.passkeyById(RESOURCE_ID) }
            .thenReturn(requireNotNull(createdResource.toPasskeyCandidate()))
        whenever { secretPropertiesActionsInteractor.provideDecryptedSecret() }
            .thenReturn(flowOf(SecretPropertyActionResult.Success(JSON_SECRET_LABEL, isSecret = true, storedSecret)))
    }

    private suspend fun registeredAndVerified(caller: CallerIdentity): RegistrationData {
        val registration = registrar.register(creationRequest(), caller) as Registered
        val parameters =
            RegistrationParameters(
                serverProperty(caller, REGISTRATION_CHALLENGE),
                listOf(PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES256)),
                true,
                true,
            )
        return webAuthnManager.verifyRegistrationResponseJSON(registration.responseJson, parameters)
    }

    private suspend fun signedAndVerified(
        registration: RegistrationData,
        caller: CallerIdentity,
        suppliedClientDataHash: ByteArray?,
    ): AuthenticationData {
        stubStoredPasskey()
        val credentialId = registeredCredentialId(registration)

        val assertion =
            signer.sign(RESOURCE_ID, getRequest(credentialId.toBase64Url()), suppliedClientDataHash, caller) as Signed

        val credentialRecord =
            CredentialRecordImpl(
                registration.attestationObject!!,
                registration.collectedClientData,
                registration.clientExtensions,
                registration.transports,
            )
        val parameters =
            AuthenticationParameters(serverProperty(caller, ASSERTION_CHALLENGE), credentialRecord, listOf(credentialId), true, true)
        return webAuthnManager.verifyAuthenticationResponseJSON(assertion.responseJson, parameters)
    }

    private fun registeredCredentialId(registration: RegistrationData): ByteArray {
        val attestedCredentialData = registration.attestationObject!!.authenticatorData.attestedCredentialData
        return requireNotNull(attestedCredentialData).credentialId
    }

    private suspend fun createdResource(): ResourceUiModel =
        ResourceUiModel(
            resourceId = RESOURCE_ID,
            resourceTypeId = RESOURCE_TYPE_ID,
            slug = V5Passkey.slug,
            folderId = null,
            permission = ResourcePermission.OWNER,
            favouriteId = null,
            modified = ZonedDateTime.parse("2026-10-27T10:00:00Z"),
            expiry = null,
            metadataKeyId = null,
            metadataKeyType = null,
            metadataJsonModel = createdMetadata(),
        )

    private suspend fun createdMetadata(): MetadataJsonModel =
        argumentCaptor<MetadataJsonModel>().run {
            verify(resourceCreateActionsInteractor).createGenericResource(eq(V5Passkey), isNull(), capture(), any())
            firstValue
        }

    private suspend fun storedSecret(): SecretJsonModel =
        argumentCaptor<SecretJsonModel>().run {
            verify(resourceCreateActionsInteractor).createGenericResource(eq(V5Passkey), isNull(), any(), capture())
            firstValue.apply {
                objectType = SecretJsonModel.OBJECT_TYPE
                resourceTypeId = RESOURCE_TYPE_ID
            }
        }

    private fun serverProperty(
        caller: CallerIdentity,
        challenge: String,
    ): ServerProperty =
        ServerProperty
            .builder()
            .origin(Origin.create(caller.caller.origin))
            .rpId(RP_ID)
            .challenge(DefaultChallenge(decodeBase64Url(challenge)))
            .build()

    private fun creationRequest(extensions: String? = null) =
        """{"rp":{"id":"$RP_ID","name":"$RP_NAME"},""" +
            """"user":{"id":"$USER_HANDLE","name":"alice","displayName":"Alice"},""" +
            """"challenge":"$REGISTRATION_CHALLENGE","pubKeyCredParams":[{"type":"public-key","alg":-7}]""" +
            extensionsMember(extensions) +
            "}"

    private fun getRequest(
        credentialId: String,
        extensions: String? = null,
    ): String =
        """{"rpId":"$RP_ID","challenge":"$ASSERTION_CHALLENGE",""" +
            """"allowCredentials":[{"type":"public-key","id":"$credentialId"}]""" +
            extensionsMember(extensions) +
            "}"

    private fun extensionsMember(extensions: String?) = extensions?.let { ""","extensions":$it""" }.orEmpty()

    private fun accountData() =
        GetSelectedAccountDataUseCase.Output(
            firstName = "First",
            lastName = "Last",
            email = "ada@passbolt.com",
            avatarUrl = null,
            url = "https://passbolt.example.com",
            serverId = null,
            label = null,
            role = null,
        )

    private companion object {
        private const val RP_ID = "example.com"
        private const val RP_NAME = "Example"
        private const val RESOURCE_TYPE_ID = "resource-type-id"
        private const val USER_HANDLE = "dXNlci1oYW5kbGU"
        private const val REGISTRATION_CHALLENGE = "cmVnaXN0cmF0aW9uLWNoYWxsZW5nZS0x"
        private const val ASSERTION_CHALLENGE = "YXNzZXJ0aW9uLWNoYWxsZW5nZS0x"
        private const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        private val BROWSER = CallerIdentity(Browser("https://example.com"), listOf(FINGERPRINT))
        private val NATIVE_APP =
            CallerIdentity(NativeApp.fromSigningCertificateHash("com.example.app", ByteArray(32) { it.toByte() }), listOf(FINGERPRINT))
    }
}
