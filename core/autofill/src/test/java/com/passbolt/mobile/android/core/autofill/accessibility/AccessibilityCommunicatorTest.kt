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

package com.passbolt.mobile.android.core.autofill.accessibility

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.common.time.TimeProvider
import com.passbolt.mobile.android.core.autofill.accessibility.AccessibilityCommunicator.Companion.PENDING_FILL_TIMEOUT
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class AccessibilityCommunicatorTest {
    private val timeProvider = FakeTimeProvider()

    @Test
    fun `set stores values and uri`() =
        runTest {
            val communicator = createCommunicator()

            communicator.set(
                username = "alice".toByteArray(),
                password = "s3cret".toByteArray(),
                totpCode = "123456".toByteArray(),
                uri = "https://example.com",
            )

            assertThat(communicator.hasPendingFill()).isTrue()
            val fill = communicator.withPendingFill { it.snapshot() }
            assertThat(fill).isEqualTo(Snapshot("alice", "s3cret", "123456", "https://example.com"))
        }

    @Test
    fun `set keeps null values`() =
        runTest {
            val communicator = createCommunicator()

            communicator.set(username = null, password = null, totpCode = "123456".toByteArray(), uri = null)

            val fill = communicator.withPendingFill { it.snapshot() }
            assertThat(fill).isEqualTo(Snapshot(null, null, "123456", null))
        }

    @Test
    fun `withPendingFill returns null when nothing is pending`() =
        runTest {
            val communicator = createCommunicator()

            assertThat(communicator.hasPendingFill()).isFalse()
            assertThat(communicator.withPendingFill { it.snapshot() }).isNull()
        }

    @Test
    fun `values are wiped and dropped when the timeout elapses without any access`() =
        runTest {
            val communicator = createCommunicator()
            val username = "alice".toByteArray()
            val password = "s3cret".toByteArray()
            val totpCode = "123456".toByteArray()
            communicator.set(username, password, totpCode, "https://example.com")

            advanceTimeBy(PENDING_FILL_TIMEOUT)
            runCurrent()

            assertThat(username.isWiped()).isTrue()
            assertThat(password.isWiped()).isTrue()
            assertThat(totpCode.isWiped()).isTrue()
            assertThat(communicator.hasPendingFill()).isFalse()
        }

    @Test
    fun `values are kept until the timeout elapses`() =
        runTest {
            val communicator = createCommunicator()
            val password = "s3cret".toByteArray()
            communicator.set(null, password, null, "https://example.com")

            advanceTimeBy(PENDING_FILL_TIMEOUT - 1.milliseconds)
            runCurrent()

            assertThat(password.isWiped()).isFalse()
            assertThat(communicator.hasPendingFill()).isTrue()
        }

    @Test
    fun `queries do not expose values when elapsed realtime passed the timeout`() =
        runTest {
            val communicator = createCommunicator()
            val password = "s3cret".toByteArray()
            communicator.set(null, password, null, "https://example.com")

            timeProvider.elapsedRealtimeMs += PENDING_FILL_TIMEOUT.inWholeMilliseconds

            assertThat(communicator.hasPendingFill()).isFalse()
            assertThat(communicator.withPendingFill { it.snapshot() }).isNull()
            assertThat(password.isWiped()).isFalse()
        }

    @Test
    fun `clearIfExpired wipes values when elapsed realtime passed the timeout`() =
        runTest {
            val communicator = createCommunicator()
            val password = "s3cret".toByteArray()
            communicator.set(null, password, null, "https://example.com")
            timeProvider.elapsedRealtimeMs += PENDING_FILL_TIMEOUT.inWholeMilliseconds

            communicator.clearIfExpired()

            assertThat(password.isWiped()).isTrue()
            assertThat(communicator.hasPendingFill()).isFalse()
        }

    @Test
    fun `clearIfExpired keeps values before the timeout`() =
        runTest {
            val communicator = createCommunicator()
            val password = "s3cret".toByteArray()
            communicator.set(null, password, null, "https://example.com")
            timeProvider.elapsedRealtimeMs += PENDING_FILL_TIMEOUT.inWholeMilliseconds - 1

            communicator.clearIfExpired()

            assertThat(password.isWiped()).isFalse()
            assertThat(communicator.hasPendingFill()).isTrue()
        }

    @Test
    fun `clear wipes values and cancels the timeout`() =
        runTest {
            val communicator = createCommunicator()
            val username = "alice".toByteArray()
            val password = "s3cret".toByteArray()
            communicator.set(username, password, null, "https://example.com")

            communicator.clear()

            assertThat(username.isWiped()).isTrue()
            assertThat(password.isWiped()).isTrue()
            assertThat(communicator.hasPendingFill()).isFalse()
            advanceUntilIdle()
            assertThat(communicator.hasPendingFill()).isFalse()
        }

    @Test
    fun `set replaces previous values, wipes them and restarts the timeout`() =
        runTest {
            val communicator = createCommunicator()
            val firstPassword = "first".toByteArray()
            val secondPassword = "second".toByteArray()
            communicator.set(null, firstPassword, null, "https://first.com")

            advanceTimeBy(20.seconds)
            communicator.set(null, secondPassword, null, "https://second.com")

            assertThat(firstPassword.isWiped()).isTrue()
            assertThat(secondPassword.isWiped()).isFalse()

            advanceTimeBy(20.seconds)
            runCurrent()
            assertThat(communicator.hasPendingFill()).isTrue()
            assertThat(communicator.withPendingFill { it.uri }).isEqualTo("https://second.com")

            advanceTimeBy(10.seconds)
            runCurrent()
            assertThat(secondPassword.isWiped()).isTrue()
            assertThat(communicator.hasPendingFill()).isFalse()
        }

    private fun TestScope.createCommunicator(): AccessibilityCommunicator {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val coroutineLaunchContext =
            object : CoroutineLaunchContext {
                override val ui: CoroutineContext = dispatcher
                override val default: CoroutineContext = dispatcher
                override val io: CoroutineContext = dispatcher
            }
        return AccessibilityCommunicator(coroutineLaunchContext, timeProvider)
    }

    private fun ByteArray.isWiped() = all { it == 0.toByte() }

    private fun AccessibilityCommunicator.PendingFill.snapshot() =
        Snapshot(
            username = username?.let { String(it) },
            password = password?.let { String(it) },
            totpCode = totpCode?.let { String(it) },
            uri = uri,
        )

    private data class Snapshot(
        val username: String?,
        val password: String?,
        val totpCode: String?,
        val uri: String?,
    )

    private class FakeTimeProvider : TimeProvider {
        var elapsedRealtimeMs = 0L

        override fun getCurrentEpochSeconds(): Long = 0L

        override fun getCurrentEpochMillis(): Long = 0L

        override fun getElapsedRealtimeMillis(): Long = elapsedRealtimeMs
    }
}
