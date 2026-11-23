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

package com.passbolt.mobile.android.feature.authentication.auth.usecase

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.commontest.TestCoroutineLaunchContext
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SystemPromptCipherHolder.Companion.LIFETIME_MILLIS
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Test
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException

@OptIn(ExperimentalCoroutinesApi::class)
class SystemPromptCipherHolderTest {
    private val coroutineLaunchContext = TestCoroutineLaunchContext()
    private val scheduler = coroutineLaunchContext.io.scheduler
    private val holder = SystemPromptCipherHolder(coroutineLaunchContext)
    private val cipher = mock<Cipher>()
    private val anotherCipher = mock<Cipher>()

    @Test
    fun `the first begin phase creates the cipher and later ones for the same account reuse it`() {
        var creations = 0
        val createCipher = {
            creations++
            cipher
        }

        assertThat(holder.cipherFor(USER_ID, createCipher)).isSameInstanceAs(cipher)
        assertThat(holder.cipherFor(USER_ID, createCipher)).isSameInstanceAs(cipher)

        assertThat(creations).isEqualTo(1)
        verify(cipher, never()).doFinal()
    }

    @Test
    fun `a begin phase for another account invalidates the held cipher and holds the new one`() {
        holder.cipherFor(USER_ID) { cipher }

        assertThat(holder.cipherFor(ANOTHER_USER_ID) { anotherCipher }).isSameInstanceAs(anotherCipher)

        verify(cipher).doFinal()
        assertThat(holder.take(ANOTHER_USER_ID)).isSameInstanceAs(anotherCipher)
    }

    @Test
    fun `a failed creation holds nothing`() {
        assertThat(holder.cipherFor(USER_ID) { null }).isNull()

        assertThat(holder.take(USER_ID)).isNull()
    }

    @Test
    fun `a failed creation for another account invalidates the previously held cipher`() {
        holder.cipherFor(USER_ID) { cipher }

        assertThat(holder.cipherFor(ANOTHER_USER_ID) { null }).isNull()

        verify(cipher).doFinal()
        assertThat(holder.take(USER_ID)).isNull()
    }

    @Test
    fun `the held cipher is taken once and left for its taker to finish`() {
        holder.cipherFor(USER_ID) { cipher }

        assertThat(holder.take(USER_ID)).isSameInstanceAs(cipher)
        assertThat(holder.take(USER_ID)).isNull()

        verify(cipher, never()).doFinal()
    }

    @Test
    fun `taking for another account invalidates the held cipher`() {
        holder.cipherFor(USER_ID) { cipher }

        assertThat(holder.take(ANOTHER_USER_ID)).isNull()

        verify(cipher).doFinal()
        assertThat(holder.take(USER_ID)).isNull()
    }

    @Test
    fun `a begin phase after the pick creates a fresh cipher`() {
        holder.cipherFor(USER_ID) { cipher }
        holder.take(USER_ID)

        assertThat(holder.cipherFor(USER_ID) { anotherCipher }).isSameInstanceAs(anotherCipher)
    }

    @Test
    fun `a discarded cipher is invalidated once and no longer held`() {
        holder.cipherFor(USER_ID) { cipher }

        holder.discard()
        holder.discard()

        verify(cipher, times(1)).doFinal()
        assertThat(holder.take(USER_ID)).isNull()
    }

    @Test
    fun `a cipher that keystore refuses to finish is still discarded`() {
        whenever(cipher.doFinal()) doThrow IllegalBlockSizeException("Key user not authenticated")
        holder.cipherFor(USER_ID) { cipher }

        holder.discard()

        assertThat(holder.take(USER_ID)).isNull()
    }

    @Test
    fun `a begin phase after a discard creates a fresh cipher`() {
        holder.cipherFor(USER_ID) { cipher }
        holder.discard()

        assertThat(holder.cipherFor(USER_ID) { anotherCipher }).isSameInstanceAs(anotherCipher)
    }

    @Test
    fun `a cipher is still held just before its lifetime ends`() {
        holder.cipherFor(USER_ID) { cipher }

        scheduler.advanceTimeBy(LIFETIME_MILLIS - 1)

        verify(cipher, never()).doFinal()
        assertThat(holder.take(USER_ID)).isSameInstanceAs(cipher)
    }

    @Test
    fun `a cipher not picked within its lifetime is invalidated`() {
        holder.cipherFor(USER_ID) { cipher }

        scheduler.advanceTimeBy(LIFETIME_MILLIS + 1)

        verify(cipher).doFinal()
        assertThat(holder.take(USER_ID)).isNull()
    }

    @Test
    fun `a later begin phase restarts the lifetime of the cipher it reuses`() {
        holder.cipherFor(USER_ID) { cipher }
        scheduler.advanceTimeBy(LIFETIME_MILLIS - 1)
        holder.cipherFor(USER_ID) { anotherCipher }

        scheduler.advanceTimeBy(LIFETIME_MILLIS - 1)

        verify(cipher, never()).doFinal()

        scheduler.advanceTimeBy(2)

        verify(cipher).doFinal()
        assertThat(holder.take(USER_ID)).isNull()
    }

    @Test
    fun `a taken cipher is not invalidated when its lifetime ends`() {
        holder.cipherFor(USER_ID) { cipher }
        holder.take(USER_ID)

        scheduler.advanceTimeBy(LIFETIME_MILLIS + 1)

        verify(cipher, never()).doFinal()
    }

    @Test
    fun `the lifetime of a taken cipher does not end the one a later begin phase holds`() {
        holder.cipherFor(USER_ID) { cipher }
        scheduler.advanceTimeBy(LIFETIME_MILLIS - 1)
        holder.take(USER_ID)
        holder.cipherFor(USER_ID) { anotherCipher }

        scheduler.advanceTimeBy(2)

        verify(anotherCipher, never()).doFinal()
        assertThat(holder.take(USER_ID)).isSameInstanceAs(anotherCipher)
    }

    @Test
    fun `invalidating a taken cipher finishes it`() {
        holder.cipherFor(USER_ID) { cipher }
        val taken = holder.take(USER_ID)

        holder.invalidate(requireNotNull(taken))

        verify(cipher).doFinal()
    }

    private companion object {
        private const val USER_ID = "user-id"
        private const val ANOTHER_USER_ID = "another-user-id"
    }
}
