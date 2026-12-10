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

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.json.Json
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.security.SecureRandom

const val WEBAUTHN_CBOR = "WEBAUTHN_CBOR"
const val WEBAUTHN_JSON = "WEBAUTHN_JSON"
const val WEBAUTHN_P256 = "WEBAUTHN_P256"

@OptIn(ExperimentalSerializationApi::class)
val webAuthnModule =
    module {
        single(named(WEBAUTHN_CBOR)) {
            Cbor {
                useDefiniteLengthEncoding = true
                preferCborLabelsOverNames = true
            }
        }
        single(named(WEBAUTHN_JSON)) {
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
                exceptionsWithDebugInfo = false
            }
        }
        single(named(WEBAUTHN_P256)) { P256.parameterSpec() }
        single { RequestJsonReader(json = get(named(WEBAUTHN_JSON))) }
        single { PasskeyPrfRequestParser(json = get(named(WEBAUTHN_JSON))) }
        singleOf(::PasskeyCreationOptionsParser)
        singleOf(::PasskeyRequestOptionsParser)
        singleOf(::PasskeyMatchCriteriaParser)
        single { PasskeySecretParser(requestJsonReader = get(), json = get(named(WEBAUTHN_JSON))) }
        single { PasskeySecretEncoder(json = get(named(WEBAUTHN_JSON))) }
        single { Es256(cbor = get(named(WEBAUTHN_CBOR)), p256 = get(named(WEBAUTHN_P256))) }
        single { AttestationObjectEncoder(cbor = get(named(WEBAUTHN_CBOR))) }
        singleOf(::AuthenticatorDataEncoder)
        single { CollectedClientDataEncoder(json = get(named(WEBAUTHN_JSON))) }
        single { PublicKeyCredentialJsonBuilder(json = get(named(WEBAUTHN_JSON))) }
        singleOf(::RegistrationResponseBuilder)
        singleOf(::AssertionResponseBuilder)
        single { PasskeyKeyMaterialGenerator(secureRandom = SecureRandom()) }
        singleOf(::PasskeySecretValidator)
        singleOf(::PasskeyPrfEvaluator)
    }
