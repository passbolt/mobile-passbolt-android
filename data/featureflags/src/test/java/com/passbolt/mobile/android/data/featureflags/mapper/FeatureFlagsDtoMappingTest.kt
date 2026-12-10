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

package com.passbolt.mobile.android.data.featureflags.mapper

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.dto.response.LegalSettingsDto
import com.passbolt.mobile.android.dto.response.PassboltSettingsDto
import com.passbolt.mobile.android.dto.response.PasskeysPluginDto
import com.passbolt.mobile.android.dto.response.PluginsDto
import com.passbolt.mobile.android.dto.response.SettingsResponseDto
import com.passbolt.mobile.android.dto.response.UrlDto
import org.junit.Test

class FeatureFlagsDtoMappingTest {
    @Test
    fun `interception enabled on the server leaves the passkey provider on`() {
        val featureFlags = settings(PasskeysPluginDto(interceptionEnabled = true)).toDomain()

        assertThat(featureFlags.isPasskeyProviderEnabled).isTrue()
    }

    @Test
    fun `interception disabled on the server turns the passkey provider off`() {
        val featureFlags = settings(PasskeysPluginDto(interceptionEnabled = false)).toDomain()

        assertThat(featureFlags.isPasskeyProviderEnabled).isFalse()
    }

    @Test
    fun `a passkeys plugin without an interception value leaves the passkey provider on`() {
        val featureFlags = settings(PasskeysPluginDto(interceptionEnabled = null)).toDomain()

        assertThat(featureFlags.isPasskeyProviderEnabled).isTrue()
    }

    @Test
    fun `a server without the passkeys plugin leaves the passkey provider on`() {
        val featureFlags = settings(passkeyResourceTypes = null).toDomain()

        assertThat(featureFlags.isPasskeyProviderEnabled).isTrue()
    }

    private fun settings(passkeyResourceTypes: PasskeysPluginDto?): SettingsResponseDto =
        SettingsResponseDto(
            passboltSettings =
                PassboltSettingsDto(
                    legalSettings =
                        LegalSettingsDto(
                            privacyPolicyUrl = UrlDto("https://passbolt.local/privacy"),
                            termsAndConditionsUrl = UrlDto("https://passbolt.local/terms"),
                        ),
                    plugins =
                        PluginsDto(
                            previewPassword = null,
                            folders = null,
                            tags = null,
                            totpResourceTypes = null,
                            rbacs = null,
                            passwordExpiry = null,
                            passwordPolicies = null,
                            passwordPoliciesUpdate = null,
                            metadata = null,
                            passkeyResourceTypes = passkeyResourceTypes,
                        ),
                ),
        )
}
