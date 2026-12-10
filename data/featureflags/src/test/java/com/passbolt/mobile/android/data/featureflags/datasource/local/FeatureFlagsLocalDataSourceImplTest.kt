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

package com.passbolt.mobile.android.data.featureflags.datasource.local

import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.architecture.result.DomainResult
import com.passbolt.mobile.android.data.featureflags.datasource.local.StorageConstants.PASSKEY_PROVIDER_KEY
import com.passbolt.mobile.android.encryptedstorage.EncryptedSharedPreferencesFactory
import com.passbolt.mobile.android.featureflags.model.FeatureFlags
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class FeatureFlagsLocalDataSourceImplTest {
    private val editor = mock<SharedPreferences.Editor>()
    private val sharedPreferences =
        mock<SharedPreferences> {
            on { edit() } doReturn editor
            on { getBoolean(any(), any()) } doAnswer { it.getArgument<Boolean>(1) }
        }
    private val encryptedSharedPreferencesFactory =
        mock<EncryptedSharedPreferencesFactory> {
            on { get(any()) } doReturn sharedPreferences
        }

    private val dataSource = FeatureFlagsLocalDataSourceImpl(encryptedSharedPreferencesFactory)

    @Test
    fun `a passkey provider switch that is off is stored under its own key`() =
        runTest {
            dataSource.setFeatureFlags(USER_ID, FeatureFlags.defaults().copy(isPasskeyProviderEnabled = false))

            verify(editor).putBoolean(PASSKEY_PROVIDER_KEY, false)
        }

    @Test
    fun `a passkey provider switch that is on is stored under its own key`() =
        runTest {
            dataSource.setFeatureFlags(USER_ID, FeatureFlags.defaults().copy(isPasskeyProviderEnabled = true))

            verify(editor).putBoolean(PASSKEY_PROVIDER_KEY, true)
        }

    @Test
    fun `a stored passkey provider switch that is off is read back as off`() =
        runTest {
            whenever(sharedPreferences.getBoolean(eq(PASSKEY_PROVIDER_KEY), any())) doReturn false

            val result = dataSource.getFeatureFlags(USER_ID)

            assertThat(result).isEqualTo(DomainResult.Finished(FeatureFlags.defaults().copy(isPasskeyProviderEnabled = false)))
        }

    @Test
    fun `a passkey provider switch that was never stored is read as on`() =
        runTest {
            val result = dataSource.getFeatureFlags(USER_ID)

            assertThat(result).isEqualTo(DomainResult.Finished(FeatureFlags.defaults()))
            assertThat(FeatureFlags.defaults().isPasskeyProviderEnabled).isTrue()
        }

    private companion object {
        private const val USER_ID = "user-id"
    }
}
