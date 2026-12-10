package com.passbolt.mobile.android.core.autofill

import com.passbolt.mobile.android.common.autofill.DetectAutofillConflict
import com.passbolt.mobile.android.core.autofill.accessibility.AccessibilityCommunicator
import com.passbolt.mobile.android.core.autofill.accessibility.AccessibilityOperationsProvider
import com.passbolt.mobile.android.core.autofill.accessibility.TrustedBrowserPackages
import com.passbolt.mobile.android.core.autofill.conflict.DetectSystemAutofillConflict
import com.passbolt.mobile.android.core.autofill.credentialprovider.ShouldUseCredentialProviderPicker
import com.passbolt.mobile.android.core.autofill.system.AutofillHintsFactory
import com.passbolt.mobile.android.core.autofill.system.BrowserSignatureVerifier
import com.passbolt.mobile.android.core.autofill.system.FillableInputsFinder
import com.passbolt.mobile.android.core.autofill.system.classification.AutofillFieldClassifier
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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

val autofillModule =
    module {
        factoryOf(::FillableInputsFinder)
        factoryOf(::AutofillFieldClassifier)
        singleOf(::TrustedBrowserPackages)
        singleOf(::BrowserSignatureVerifier)
        singleOf(::AccessibilityOperationsProvider)
        singleOf(::AccessibilityCommunicator)
        single {
            AutofillHintsFactory(
                resources = get(),
                appContext = androidContext(),
            )
        }
        factoryOf(::DetectSystemAutofillConflict) bind DetectAutofillConflict::class
        factoryOf(::ShouldUseCredentialProviderPicker)
    }
