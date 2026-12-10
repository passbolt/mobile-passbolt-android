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

package com.passbolt.mobile.android.core.autofill.credentialprovider

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.autofill.AutofillInformationProvider
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class ShouldUseCredentialProviderPickerTest {
    private val autofillInformationProvider = mock<AutofillInformationProvider>()
    private val shouldUseCredentialProviderPicker = ShouldUseCredentialProviderPicker(autofillInformationProvider)

    @Test
    fun `picker should be used when it is supported and accessibility autofill is not set up`() {
        whenever(autofillInformationProvider.isCredentialProviderPickerSupported()) doReturn true
        whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false

        assertThat(shouldUseCredentialProviderPicker()).isTrue()
    }

    @Test
    fun `picker should not be used when it is not supported`() {
        whenever(autofillInformationProvider.isCredentialProviderPickerSupported()) doReturn false
        whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false

        assertThat(shouldUseCredentialProviderPicker()).isFalse()
    }

    @Test
    fun `picker should not be used when accessibility autofill is set up`() {
        whenever(autofillInformationProvider.isCredentialProviderPickerSupported()) doReturn true
        whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn true

        assertThat(shouldUseCredentialProviderPicker()).isFalse()
    }
}
