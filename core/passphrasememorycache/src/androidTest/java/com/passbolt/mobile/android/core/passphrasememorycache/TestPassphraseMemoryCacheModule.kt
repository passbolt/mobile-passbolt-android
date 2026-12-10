package com.passbolt.mobile.android.core.passphrasememorycache

import androidx.lifecycle.ProcessLifecycleOwner
import com.passbolt.mobile.android.common.datarefresh.DataRefreshTrackingFlow
import com.passbolt.mobile.android.common.time.TimeProvider
import com.passbolt.mobile.android.commontest.TestCoroutineLaunchContext
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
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

@ExperimentalCoroutinesApi
internal val testCoroutineLaunchContext = TestCoroutineLaunchContext()

@ExperimentalCoroutinesApi
internal var testIsAuthRequiredOnEveryEntry = true

internal val testTimeProvider = TestElapsedRealtimeProvider()

@ExperimentalCoroutinesApi
internal val testPassphraseMemoryCacheModule =
    module {
        single {
            PassphraseMemoryCache(
                coroutineLaunchContext = get(),
                lifecycleOwner = get(named<ProcessLifecycleOwner>()),
                dataRefreshTrackingFlow = get(),
                authOnEveryEntryChecker = AuthOnEveryEntryChecker { testIsAuthRequiredOnEveryEntry },
                timeProvider = testTimeProvider,
            )
        }
        factory<CoroutineLaunchContext> {
            testCoroutineLaunchContext
        }
        factory(named<ProcessLifecycleOwner>()) {
            ProcessLifecycleOwner.get()
        }
        singleOf(::DataRefreshTrackingFlow)
    }

internal class TestElapsedRealtimeProvider : TimeProvider {
    @Volatile
    private var elapsedRealtimeMillis = 0L

    fun advanceBy(millis: Long) {
        elapsedRealtimeMillis += millis
    }

    override fun getCurrentEpochSeconds(): Long = error("Not used")

    override fun getCurrentEpochMillis(): Long = error("Not used")

    override fun getElapsedRealtimeMillis(): Long = elapsedRealtimeMillis
}
