package com.passbolt.mobile.android.core.autofill.accessibility

import com.passbolt.mobile.android.common.extension.erase
import com.passbolt.mobile.android.common.time.TimeProvider
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Duration.Companion.seconds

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
class AccessibilityCommunicator(
    coroutineLaunchContext: CoroutineLaunchContext,
    private val timeProvider: TimeProvider,
) {
    private val lock = ReentrantLock()
    private var entry: Entry? = null
    private var expiryJob: Job? = null
    private val expiryScope = CoroutineScope(SupervisorJob() + coroutineLaunchContext.ui)

    fun set(
        username: ByteArray?,
        password: ByteArray?,
        totpCode: ByteArray?,
        uri: String?,
    ) {
        lock.withLock {
            clearLocked()
            entry =
                Entry(
                    fill = PendingFill(username, password, totpCode, uri),
                    storedAtElapsedRealtimeMillis = timeProvider.getElapsedRealtimeMillis(),
                )
            expiryJob =
                expiryScope.launch {
                    delay(PENDING_FILL_TIMEOUT)
                    Timber.d("Pending accessibility fill timed out")
                    clear()
                }
        }
        Timber.d("Pending accessibility fill stored")
    }

    fun hasPendingFill(): Boolean =
        lock.withLock {
            entry?.isExpired() == false
        }

    fun <T> withPendingFill(block: (PendingFill) -> T): T? =
        lock.withLock {
            entry?.takeUnless { it.isExpired() }?.fill?.let(block)
        }

    fun clearIfExpired() {
        lock.withLock {
            if (entry?.isExpired() == true) {
                Timber.d("Pending accessibility fill expired")
                clearLocked()
            }
        }
    }

    fun clear() {
        lock.withLock { clearLocked() }
    }

    private fun clearLocked() {
        entry?.fill?.erase()
        entry = null
        expiryJob?.cancel()
        expiryJob = null
    }

    private fun Entry.isExpired(): Boolean =
        timeProvider.getElapsedRealtimeMillis() - storedAtElapsedRealtimeMillis >= PENDING_FILL_TIMEOUT.inWholeMilliseconds

    class PendingFill internal constructor(
        val username: ByteArray?,
        val password: ByteArray?,
        val totpCode: ByteArray?,
        val uri: String?,
    ) {
        internal fun erase() {
            username?.erase()
            password?.erase()
            totpCode?.erase()
        }
    }

    private class Entry(
        val fill: PendingFill,
        val storedAtElapsedRealtimeMillis: Long,
    )

    companion object {
        internal val PENDING_FILL_TIMEOUT = 30.seconds
    }
}
