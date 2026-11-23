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

package com.passbolt.mobile.android.feature.main.mainscreen.encouragements

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.autofill.AutofillInformationProvider
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.preferences.AccountFlagsUpdate
import com.passbolt.mobile.android.domain.preferences.AccountPreferencesRepository
import com.passbolt.mobile.android.ui.AccountFlagsUiModel
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

private const val USER_ID = "userId"

class EncouragementsInteractorTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    single { mock<AccountPreferencesRepository>() }
                    single { mock<AutofillInformationProvider>() }
                    single {
                        mock<GetSelectedAccountUseCase> {
                            on { execute(Unit) } doReturn GetSelectedAccountUseCase.Output(USER_ID)
                        }
                    }
                    factoryOf(::EncouragementsInteractor)
                },
            )
        }

    private lateinit var accountPreferencesRepository: AccountPreferencesRepository
    private lateinit var autofillInformationProvider: AutofillInformationProvider
    private lateinit var interactor: EncouragementsInteractor

    @Before
    fun setUp() {
        accountPreferencesRepository = get()
        autofillInformationProvider = get()
        interactor = get()
    }

    @Test
    fun `credential provider encouragement should be shown when supported, not set and not shown before`() {
        stubAccountFlags(wasCredentialProviderDialogShown = false)
        whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
        whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false

        assertThat(interactor.shouldShowCredentialProviderEncouragement()).isTrue()
    }

    @Test
    fun `credential provider encouragement should be shown once per account`() {
        stubAccountFlags(wasCredentialProviderDialogShown = true)
        whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
        whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false

        assertThat(interactor.shouldShowCredentialProviderEncouragement()).isFalse()
    }

    @Test
    fun `credential provider encouragement should not be shown below android 14`() {
        stubAccountFlags(wasCredentialProviderDialogShown = false)
        whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn false

        assertThat(interactor.shouldShowCredentialProviderEncouragement()).isFalse()
        verify(autofillInformationProvider, never()).isPassboltCredentialProviderSet()
    }

    @Test
    fun `credential provider encouragement should not be shown when passbolt is already the provider`() {
        stubAccountFlags(wasCredentialProviderDialogShown = false)
        whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
        whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn true

        assertThat(interactor.shouldShowCredentialProviderEncouragement()).isFalse()
    }

    @Test
    fun `marking the credential provider encouragement as shown should persist the account flag`() {
        interactor.credentialProviderEncouragementShown()

        verify(accountPreferencesRepository).updateAccountFlags(
            AccountFlagsUpdate(wasCredentialProviderDialogShown = true),
            USER_ID,
        )
    }

    private fun stubAccountFlags(wasCredentialProviderDialogShown: Boolean) {
        whenever(accountPreferencesRepository.getAccountFlags(USER_ID)) doReturn
            AccountFlagsUiModel(
                wasChromeNativeAutofillDialogShown = false,
                wasCredentialProviderDialogShown = wasCredentialProviderDialogShown,
            )
    }
}
