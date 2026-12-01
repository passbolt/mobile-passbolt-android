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

import com.passbolt.mobile.android.common.urimatcher.PublicSuffixChecker
import com.passbolt.mobile.android.core.webauthn.ParseResult
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.PasskeyCreationOptions
import com.passbolt.mobile.android.core.webauthn.PasskeyCreationOptionsParser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.Accepted
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.Malformed
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIdIsPublicSuffix
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIdMissing
import timber.log.Timber

class PasskeyCreationRequestChecker(
    private val passkeyCreationOptionsParser: PasskeyCreationOptionsParser,
    private val publicSuffixChecker: PublicSuffixChecker,
) {
    fun check(
        requestJson: String,
        caller: WebAuthnCaller,
    ): PasskeyCreationRequestCheck =
        when (val parsed = passkeyCreationOptionsParser.parse(requestJson, caller)) {
            is Parsed -> checked(parsed.options)
            ParseResult.Malformed -> Malformed
            ParseResult.RelyingPartyIdMissing -> RelyingPartyIdMissing
        }

    private fun checked(options: PasskeyCreationOptions): PasskeyCreationRequestCheck =
        if (isPublicSuffix(options.rpId)) RelyingPartyIdIsPublicSuffix else Accepted(options)

    private fun isPublicSuffix(relyingPartyId: String): Boolean =
        try {
            relyingPartyId != "localhost" && publicSuffixChecker.isPublicSuffix(relyingPartyId)
        } catch (_: IllegalArgumentException) {
            Timber.w("[CredMan] The relying party id could not be looked up in the public suffix list, it is treated as a public suffix")
            true
        }
}
