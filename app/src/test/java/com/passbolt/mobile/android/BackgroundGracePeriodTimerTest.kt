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

package com.passbolt.mobile.android

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.common.time.TimeProvider
import org.junit.Test

class BackgroundGracePeriodTimerTest {
    private val timeProvider = FakeElapsedRealtimeProvider()
    private val timer = BackgroundGracePeriodTimer(timeProvider = timeProvider)

    @Test
    fun `isWithinGracePeriod returns false when no background event recorded`() {
        assertThat(timer.isWithinGracePeriod()).isFalse()
    }

    @Test
    fun `isWithinGracePeriod returns true immediately after going to background`() {
        timer.start()

        assertThat(timer.isWithinGracePeriod()).isTrue()
    }

    @Test
    fun `isWithinGracePeriod returns true just before grace period expires`() {
        timer.start()
        timeProvider.advanceBy(BackgroundGracePeriodTimer.GRACE_PERIOD_MILLIS - 1)

        assertThat(timer.isWithinGracePeriod()).isTrue()
    }

    @Test
    fun `isWithinGracePeriod returns false once elapsed realtime reaches grace period`() {
        timer.start()
        timeProvider.advanceBy(BackgroundGracePeriodTimer.GRACE_PERIOD_MILLIS)

        assertThat(timer.isWithinGracePeriod()).isFalse()
    }

    @Test
    fun `reset resets the timer`() {
        timer.start()
        assertThat(timer.isWithinGracePeriod()).isTrue()

        timer.reset()
        assertThat(timer.isWithinGracePeriod()).isFalse()
    }

    @Test
    fun `grace period restarts on subsequent background events`() {
        timer.start()
        timeProvider.advanceBy(BackgroundGracePeriodTimer.GRACE_PERIOD_MILLIS + 1)
        assertThat(timer.isWithinGracePeriod()).isFalse()

        // go foreground then background again
        timer.reset()
        timer.start()
        assertThat(timer.isWithinGracePeriod()).isTrue()

        timeProvider.advanceBy(BackgroundGracePeriodTimer.GRACE_PERIOD_MILLIS - 1)
        assertThat(timer.isWithinGracePeriod()).isTrue()
    }

    @Test
    fun `start measures the grace period from the latest background event`() {
        timer.start()
        timeProvider.advanceBy(BackgroundGracePeriodTimer.GRACE_PERIOD_MILLIS - 1)
        timer.start()
        timeProvider.advanceBy(BackgroundGracePeriodTimer.GRACE_PERIOD_MILLIS - 1)

        assertThat(timer.isWithinGracePeriod()).isTrue()
    }

    private class FakeElapsedRealtimeProvider : TimeProvider {
        private var elapsedRealtimeMillis = 0L

        fun advanceBy(millis: Long) {
            elapsedRealtimeMillis += millis
        }

        override fun getCurrentEpochSeconds(): Long = error("Not used")

        override fun getCurrentEpochMillis(): Long = error("Not used")

        override fun getElapsedRealtimeMillis(): Long = elapsedRealtimeMillis
    }
}
