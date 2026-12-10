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

package com.passbolt.mobile.android.core.webauthn

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.webauthn.ParseResult.Malformed
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.TestVectors.BROWSER
import com.passbolt.mobile.android.core.webauthn.TestVectors.NONE_ATTESTATION_OBJECT_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.REGISTRATION_AUTHENTICATOR_DATA_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_COSE_KEY_HEX
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get

class WebAuthnModuleTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnModule)
        }

    @Test
    fun `the production module resolves every collaborator as a singleton`() {
        assertThat(get<PasskeyCreationOptionsParser>()).isSameInstanceAs(get<PasskeyCreationOptionsParser>())
        assertThat(get<PasskeyRequestOptionsParser>()).isSameInstanceAs(get<PasskeyRequestOptionsParser>())
        assertThat(get<PasskeyMatchCriteriaParser>()).isSameInstanceAs(get<PasskeyMatchCriteriaParser>())
        assertThat(get<PasskeySecretParser>()).isSameInstanceAs(get<PasskeySecretParser>())
        assertThat(get<PasskeySecretEncoder>()).isSameInstanceAs(get<PasskeySecretEncoder>())
        assertThat(get<RegistrationResponseBuilder>()).isSameInstanceAs(get<RegistrationResponseBuilder>())
        assertThat(get<AssertionResponseBuilder>()).isSameInstanceAs(get<AssertionResponseBuilder>())
        assertThat(get<Es256>()).isSameInstanceAs(get<Es256>())
        assertThat(get<AuthenticatorDataEncoder>()).isSameInstanceAs(get<AuthenticatorDataEncoder>())
        assertThat(get<CollectedClientDataEncoder>()).isSameInstanceAs(get<CollectedClientDataEncoder>())
        assertThat(get<AttestationObjectEncoder>()).isSameInstanceAs(get<AttestationObjectEncoder>())
        assertThat(get<PublicKeyCredentialJsonBuilder>()).isSameInstanceAs(get<PublicKeyCredentialJsonBuilder>())
        assertThat(get<RequestJsonReader>()).isSameInstanceAs(get<RequestJsonReader>())
        assertThat(get<PasskeyKeyMaterialGenerator>()).isSameInstanceAs(get<PasskeyKeyMaterialGenerator>())
        assertThat(get<PasskeySecretValidator>()).isSameInstanceAs(get<PasskeySecretValidator>())
        assertThat(get<PasskeyPrfEvaluator>()).isSameInstanceAs(get<PasskeyPrfEvaluator>())
        assertThat(get<PasskeyPrfRequestParser>()).isSameInstanceAs(get<PasskeyPrfRequestParser>())
    }

    @Test
    fun `the production request json is strict`() {
        val parser = get<PasskeyRequestOptionsParser>()

        assertThat(parser.parse("""{rpId:'example.com',challenge:'AAECAw'}""", BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse("""{"rpId":"example.com","challenge":"AAECAw"} trailing""", BROWSER)).isEqualTo(Malformed)
        assertThat((parser.parse("""{"rpId":"example.com","challenge":"AAECAw"}""", BROWSER) as Parsed).options.rpId)
            .isEqualTo("example.com")
    }

    @Test
    fun `the production cbor format produces the canonical vectors`() {
        assertThat(get<AttestationObjectEncoder>().none(REGISTRATION_AUTHENTICATOR_DATA_HEX.hexToBytes()).toHex())
            .isEqualTo(NONE_ATTESTATION_OBJECT_HEX)
        assertThat(get<Es256>().coseEncodedPublicKey(TestVectors.rfc8152PublicKey()).toHex()).isEqualTo(RFC8152_COSE_KEY_HEX)
    }

    @Test
    fun `the key material generator produces usable key material`() {
        val generator = get<PasskeyKeyMaterialGenerator>()

        assertThat(generator.generateCredentialId()).hasLength(32)
        assertThat(generator.generateHmacSeed()).hasLength(32)
        assertThat(generator.generateKeyPair().private.format).isEqualTo("PKCS#8")
    }

    @Test
    fun `the production curve parameters are P-256`() {
        assertThat(get<Es256>().isP256(TestVectors.rfc8152PrivateKey())).isTrue()
    }
}
