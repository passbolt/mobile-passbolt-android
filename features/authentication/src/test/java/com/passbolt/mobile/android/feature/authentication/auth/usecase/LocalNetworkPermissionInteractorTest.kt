package com.passbolt.mobile.android.feature.authentication.auth.usecase

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.common.localnetwork.LocalNetworkPermissionProvider
import com.passbolt.mobile.android.domain.preferences.GlobalPreferencesUpdate
import com.passbolt.mobile.android.domain.preferences.PreferencesDefaults
import com.passbolt.mobile.android.domain.preferences.usecase.GetGlobalPreferencesUseCase
import com.passbolt.mobile.android.domain.preferences.usecase.UpdateGlobalPreferencesUseCase
import com.passbolt.mobile.android.ui.GlobalPreferencesUiModel
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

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

class LocalNetworkPermissionInteractorTest {
    private val localNetworkPermissionProvider = mock<LocalNetworkPermissionProvider>()
    private val getGlobalPreferencesUseCase = mock<GetGlobalPreferencesUseCase>()
    private val updateGlobalPreferencesUseCase = mock<UpdateGlobalPreferencesUseCase>()
    private val interactor =
        LocalNetworkPermissionInteractor(
            localNetworkPermissionProvider,
            getGlobalPreferencesUseCase,
            updateGlobalPreferencesUseCase,
        )

    @Test
    fun `permission that is not missing is never asked for`() =
        runTest {
            stubPermissionMissing(false)

            assertThat(interactor.shouldAskForPermission(SERVER_URL)).isFalse()
            assertThat(interactor.isPermissionMissing).isFalse()
            verify(getGlobalPreferencesUseCase, never()).execute(Unit)
        }

    @Test
    fun `missing permission is asked for unless the dialog was hidden`() =
        runTest {
            stubPermissionMissing(true)

            stubDialogHidden(false)
            assertThat(interactor.shouldAskForPermission(SERVER_URL)).isTrue()

            stubDialogHidden(true)
            assertThat(interactor.shouldAskForPermission(SERVER_URL)).isFalse()
            assertThat(interactor.isPermissionMissing).isTrue()
        }

    @Test
    fun `skipping the permission hides the dialog for the future`() {
        interactor.permissionSkipped()

        verify(updateGlobalPreferencesUseCase).execute(GlobalPreferencesUpdate(isLocalNetworkPermissionDialogHidden = true))
    }

    @Test
    fun `granted permission is no longer missing and nothing is remembered`() {
        interactor.permissionResolved(granted = true)

        assertThat(interactor.isPermissionMissing).isFalse()
        verify(updateGlobalPreferencesUseCase, never()).execute(any())
    }

    @Test
    fun `denied permission stays missing and hides the dialog for the future`() {
        interactor.permissionResolved(granted = false)

        assertThat(interactor.isPermissionMissing).isTrue()
        verify(updateGlobalPreferencesUseCase).execute(GlobalPreferencesUpdate(isLocalNetworkPermissionDialogHidden = true))
    }

    private fun stubPermissionMissing(isMissing: Boolean) {
        localNetworkPermissionProvider.stub {
            onBlocking { shouldRequestLocalNetworkPermission(SERVER_URL) } doReturn isMissing
        }
    }

    private fun stubDialogHidden(isHidden: Boolean) {
        whenever(getGlobalPreferencesUseCase.execute(Unit)) doReturn
            GlobalPreferencesUiModel(
                areDebugLogsEnabled = false,
                debugLogFileCreationDateTime = null,
                debugLogLastAppVersion = null,
                isHideRootDialogEnabled = false,
                isAuthRequiredOnEveryEntry = false,
                apiFetchPageSize = PreferencesDefaults.API_FETCH_PAGE_SIZE,
                isApiFetchPageSizeManuallySet = false,
                accessibilityPoliciesConsentGiven = false,
                deprecatedOsWarningHiddenForSdk = null,
                isLocalNetworkPermissionDialogHidden = isHidden,
                isCopyTotpOnAutofillEnabled = false,
            )
    }

    private companion object {
        const val SERVER_URL = "https://passbolt.local"
    }
}
