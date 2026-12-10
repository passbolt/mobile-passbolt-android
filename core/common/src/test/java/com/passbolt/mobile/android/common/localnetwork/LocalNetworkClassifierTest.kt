package com.passbolt.mobile.android.common.localnetwork

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.net.InetAddress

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

@ExperimentalCoroutinesApi
class LocalNetworkClassifierTest {
    private val classifier: LocalNetworkClassifier =
        InetAddressLocalNetworkClassifier(
            coroutineLaunchContext = testCoroutineLaunchContext(UnconfinedTestDispatcher()),
        )

    @Test
    fun `literal private range urls are local`() =
        runTest {
            listOf(
                "https://192.168.1.10",
                "https://10.0.0.5:8443",
                "https://10.255.255.255",
                "https://172.16.0.1",
                "https://172.31.255.255/path",
                "https://169.254.1.1",
                "https://100.64.0.1",
                "https://100.127.255.255",
                "https://[fc00::1]",
                "https://[fd00::1]",
                "https://[fe80::1]",
            ).forEach {
                assertWithMessage(it).that(classifier.isLocalNetworkUrl(it)).isTrue()
            }
        }

    @Test
    fun `mdns dot local urls are local without resolving`() =
        runTest {
            listOf(
                "https://my-server.local",
                "https://my-server.LOCAL:8443/setup",
            ).forEach {
                assertWithMessage(it).that(classifier.isLocalNetworkUrl(it)).isTrue()
            }
        }

    @Test
    fun `literal public range urls are not local`() =
        runTest {
            listOf(
                "https://8.8.8.8",
                "https://1.1.1.1",
                "https://172.32.0.1",
                "https://100.63.255.255",
                "https://100.128.0.1",
                "https://[2001:4860:4860::8888]",
                "https://[2606:4700:4700::1111]",
            ).forEach {
                assertWithMessage(it).that(classifier.isLocalNetworkUrl(it)).isFalse()
            }
        }

    @Test
    fun `loopback urls are not local`() =
        runTest {
            listOf(
                "http://127.0.0.1:8080",
                "http://[::1]",
            ).forEach {
                assertWithMessage(it).that(classifier.isLocalNetworkUrl(it)).isFalse()
            }
        }

    @Test
    fun `unparseable url is treated as not local`() =
        runTest {
            listOf(
                "not a url",
                "",
            ).forEach {
                assertWithMessage(it).that(classifier.isLocalNetworkUrl(it)).isFalse()
            }
        }

    @Test
    fun `host name resolving to a private address is local`() =
        runTest {
            val resolvingClassifier =
                InetAddressLocalNetworkClassifier(
                    coroutineLaunchContext = testCoroutineLaunchContext(StandardTestDispatcher(testScheduler)),
                    resolveHost = { listOf(InetAddress.getByName(PRIVATE_ADDRESS)) },
                )

            assertThat(resolvingClassifier.isLocalNetworkUrl(HOST_NAME_URL)).isTrue()
        }

    @Test
    fun `host name resolving slower than the timeout is treated as not local`() =
        runTest {
            val slowClassifier =
                InetAddressLocalNetworkClassifier(
                    coroutineLaunchContext = testCoroutineLaunchContext(StandardTestDispatcher(testScheduler)),
                    resolveHost = {
                        delay(SLOW_RESOLUTION_MILLIS)
                        listOf(InetAddress.getByName(PRIVATE_ADDRESS))
                    },
                )

            assertThat(slowClassifier.isLocalNetworkUrl(HOST_NAME_URL)).isFalse()
        }

    private fun testCoroutineLaunchContext(dispatcher: TestDispatcher) =
        object : CoroutineLaunchContext {
            override val ui = dispatcher
            override val default = dispatcher
            override val io = dispatcher
        }

    private companion object {
        const val HOST_NAME_URL = "https://passbolt.example.com"
        const val PRIVATE_ADDRESS = "192.168.1.10"
        const val SLOW_RESOLUTION_MILLIS = 10_000L
    }
}
