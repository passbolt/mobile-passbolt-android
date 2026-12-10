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

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.passbolt.mobile.android.commontest.urimatcher.TestPublicSuffixChecker
import com.passbolt.mobile.android.core.webauthn.PasskeyCreationOptionsParser
import com.passbolt.mobile.android.core.webauthn.PasskeyKeyMaterialGenerator
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfEvaluator
import com.passbolt.mobile.android.core.webauthn.PasskeySecretEncoder
import com.passbolt.mobile.android.core.webauthn.RegistrationResponseBuilder
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.core.webauthn.decodeBase64Url
import com.passbolt.mobile.android.core.webauthn.toBase64Url
import com.passbolt.mobile.android.core.webauthn.webAuthnModule
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult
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
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestChecker
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.serializers.jsonschema.SchemaEntity
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.junit.Rule
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.spec.ECGenParameterSpec

internal abstract class PasskeyRegistrationInteractorTestSetup : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnModule, jsonModelModule)
        }

    protected val isPasskeyProviderEnabledUseCase = mock<IsPasskeyProviderEnabledUseCase>()
    protected val callerVerifier = mock<CallerVerifier>()
    protected val ownServerMatcher = mock<OwnServerMatcher>()
    protected val passkeyCandidatesProvider = mock<PasskeyCandidatesProvider>()
    protected val resourceAccessInteractor = mock<ResourceAccessInteractor>()
    protected val passkeyKeyMaterialGenerator = mock<PasskeyKeyMaterialGenerator>()
    protected val resourceCreateActionsInteractor = mock<ResourceCreateActionsInteractor>()

    protected val keyPair = p256KeyPair()
    protected val pkcs8PrivateKey: ByteArray = keyPair.private.encoded
    protected val pkcs8PrivateKeyBase64Url = pkcs8PrivateKey.toBase64Url()
    protected val credWithUv = ByteArray(32) { (it + 1).toByte() }
    protected val credWithUvBase64Url = credWithUv.toBase64Url()
    protected val credWithoutUv = ByteArray(32) { (it + 101).toByte() }
    protected val credWithoutUvBase64Url = credWithoutUv.toBase64Url()

    protected val interactor by lazy { interactor(get<PasskeyPrfEvaluator>()) }

    protected fun interactor(passkeyPrfEvaluator: PasskeyPrfEvaluator) =
        PasskeyRegistrationInteractor(
            isPasskeyProviderEnabledUseCase = isPasskeyProviderEnabledUseCase,
            passkeyCreationRequestChecker =
                PasskeyCreationRequestChecker(get<PasskeyCreationOptionsParser>(), TestPublicSuffixChecker(), ownServerMatcher),
            callerVerifier = callerVerifier,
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
        whenever { isPasskeyProviderEnabledUseCase.execute(Unit) }.thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = true))
        whenever { callerVerifier.isAllowed(any(), any()) }.thenReturn(true)
        whenever(ownServerMatcher.matches(any())).thenReturn(false)
        whenever { passkeyCandidatesProvider.passkeysMatching(any()) }.thenReturn(emptyList())
        whenever { resourceAccessInteractor.canCreateV5Resource(null) }.thenReturn(true)
        whenever(passkeyKeyMaterialGenerator.generateKeyPair())
            .thenReturn(KeyPair(keyPair.public, RecordingPrivateKey(pkcs8PrivateKey)))
        whenever(passkeyKeyMaterialGenerator.generateCredentialId()).thenReturn(CREDENTIAL_ID.copyOf())
        whenever(passkeyKeyMaterialGenerator.generateHmacSeed()).thenReturn(credWithUv, credWithoutUv)
        whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
            .thenReturn(flowOf(Success(RESOURCE_ID, RP_NAME)))
    }

    protected suspend fun createdMetadata(): MetadataJsonModel =
        argumentCaptor<MetadataJsonModel>().run {
            verify(resourceCreateActionsInteractor).createGenericResource(eq(V5Passkey), isNull(), capture(), any())
            firstValue
        }

    protected suspend fun lastCreatedMetadata(): MetadataJsonModel =
        argumentCaptor<MetadataJsonModel>().run {
            verify(resourceCreateActionsInteractor, atLeastOnce()).createGenericResource(eq(V5Passkey), isNull(), capture(), any())
            lastValue
        }

    protected suspend fun createdSecret(): SecretJsonModel =
        argumentCaptor<SecretJsonModel>().run {
            verify(resourceCreateActionsInteractor).createGenericResource(eq(V5Passkey), isNull(), any(), capture())
            firstValue
        }

    protected suspend fun createdSecretMembers(): JsonObject = JsonParser.parseString(requireNotNull(createdSecret().json)).asJsonObject

    protected suspend fun lastCreatedSecretMembers(): JsonObject =
        argumentCaptor<SecretJsonModel>().run {
            verify(resourceCreateActionsInteractor, atLeastOnce()).createGenericResource(eq(V5Passkey), isNull(), any(), capture())
            JsonParser.parseString(requireNotNull(lastValue.json)).asJsonObject
        }

    protected fun clientData(registration: Registered): JsonObject {
        val response = JsonParser.parseString(registration.responseJson).asJsonObject
        val encodedClientData = response["response"].asJsonObject["clientDataJSON"].asString
        return JsonParser.parseString(String(decodeBase64Url(encodedClientData), Charsets.UTF_8)).asJsonObject
    }

    protected fun creationFailures(): List<ResourceCreateActionResult> =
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
        )

    protected fun metadataKeyReviews(): List<ResourceCreateActionResult> =
        listOf(
            MetadataKeyModified(mock()),
            MetadataKeyDeleted(mock()),
        )

    protected fun creationRequest(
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

    protected fun prfExtension(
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

    protected fun extensionResults(registration: Registered): JsonObject =
        JsonParser.parseString(registration.responseJson).asJsonObject["clientExtensionResults"].asJsonObject

    protected fun publicKeyEntry(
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
        val encodedKey: ByteArray,
    ) : PrivateKey {
        override fun getAlgorithm() = "EC"

        override fun getFormat() = "PKCS#8"

        override fun getEncoded() = encodedKey
    }

    protected companion object {
        const val RP_ID = "example.com"
        const val RP_NAME = "Example"
        const val USER_NAME = "alice"
        const val USER_DISPLAY_NAME = "Alice"
        const val USER_HANDLE = "dXNlci0x"
        const val CHALLENGE_PADDED = "AAECAw=="
        const val CHALLENGE = "AAECAw"
        const val BROWSER_ORIGIN = "https://example.com"
        const val NATIVE_PACKAGE = "com.example.app"
        const val EXCLUDED_CREDENTIAL_ID = "Y3JlZGVudGlhbC1hYg"
        const val ES256 = -7
        const val RS256 = -257
        const val REGISTRATION_FLAGS: Byte = 0x5D
        const val SEED_BASE64URL_LENGTH = 43
        const val PRF_INPUT = "cHJmLWlucHV0"
        const val SECOND_PRF_INPUT = "cHJmLWlucHV0LTI"
        const val PRF_OUTPUT = "0SSGBNYRD46T-VvxflWuVJVwJRrrvKJXtTIZIZ-PEPU"
        const val SECOND_PRF_OUTPUT = "oUnESncFpTLRcgS8KZCMcwQ8fxkREzHDIWe8PB1-CDQ"
        const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        val CREDENTIAL_ID = ByteArray(32) { it.toByte() }
        val CREDENTIAL_ID_BASE64URL = CREDENTIAL_ID.toBase64Url()
        val BROWSER = CallerIdentity(Browser(BROWSER_ORIGIN), listOf(FINGERPRINT))
        val NATIVE_APP = CallerIdentity(NativeApp(NATIVE_PACKAGE, "apk-key-hash"), listOf(FINGERPRINT))
    }
}
