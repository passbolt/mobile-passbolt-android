package com.passbolt.mobile.android.common

import com.passbolt.mobile.android.common.coroutinetimer.CoroutineTimerFactory
import com.passbolt.mobile.android.common.coroutinetimer.TimerFactory
import com.passbolt.mobile.android.common.datarefresh.DataRefreshTrackingFlow
import com.passbolt.mobile.android.common.hash.MessageDigestHash
import com.passbolt.mobile.android.common.locale.AndroidLocaleProvider
import com.passbolt.mobile.android.common.locale.LocaleProvider
import com.passbolt.mobile.android.common.localnetwork.AndroidLocalNetworkPermissionProvider
import com.passbolt.mobile.android.common.localnetwork.InetAddressLocalNetworkClassifier
import com.passbolt.mobile.android.common.localnetwork.LocalNetworkClassifier
import com.passbolt.mobile.android.common.localnetwork.LocalNetworkPermissionProvider
import com.passbolt.mobile.android.common.time.AndroidTimeProvider
import com.passbolt.mobile.android.common.time.TimeProvider
import com.passbolt.mobile.android.common.urimatcher.AutofillUriMatcher
import com.passbolt.mobile.android.common.urimatcher.OkHttpPublicSuffixChecker
import com.passbolt.mobile.android.common.urimatcher.PublicSuffixChecker
import com.passbolt.mobile.android.common.usecase.FetchFileAsStringUseCase
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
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

val commonModule =
    module {
        single {
            ResourceDimenProvider(
                androidApplication().resources,
            )
        }
        singleOf(::AndroidTimeProvider) bind TimeProvider::class
        singleOf(::AndroidLocaleProvider) bind LocaleProvider::class
        singleOf(::FetchFileAsStringUseCase)
        singleOf(::MessageDigestHash)
        singleOf(::CoroutineTimerFactory) bind TimerFactory::class
        singleOf(::DataRefreshTrackingFlow)
        singleOf(::OkHttpPublicSuffixChecker) bind PublicSuffixChecker::class
        singleOf(::AutofillUriMatcher)
        single<LocalNetworkClassifier> { InetAddressLocalNetworkClassifier(coroutineLaunchContext = get()) }
        single<LocalNetworkPermissionProvider> {
            AndroidLocalNetworkPermissionProvider(
                appContext = androidContext(),
                localNetworkClassifier = get(),
            )
        }
    }
