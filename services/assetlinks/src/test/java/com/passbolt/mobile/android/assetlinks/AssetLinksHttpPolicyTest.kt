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

package com.passbolt.mobile.android.assetlinks

import com.google.common.truth.Truth.assertThat
import okhttp3.Authenticator
import okhttp3.ConnectionSpec
import okhttp3.CookieJar
import okhttp3.Request
import okhttp3.TlsVersion
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.HttpURLConnection.HTTP_MOVED_TEMP
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import java.net.UnknownServiceException

class AssetLinksHttpPolicyTest {
    private val server = MockWebServer()

    private val cleartextClient =
        AssetLinksHttpPolicy
            .clientBuilder()
            .connectionSpecs(listOf(ConnectionSpec.CLEARTEXT))
            .build()

    private val client = AssetLinksHttpPolicy.clientBuilder().build()

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `the request carries no cookie, not even one the server set before`() {
        server.enqueue(MockResponse().setHeader("Set-Cookie", "session=secret; Path=/"))
        server.enqueue(MockResponse())

        repeat(2) { cleartextClient.newCall(statementListRequest()).execute().close() }

        repeat(2) { assertThat(server.takeRequest().getHeader("Cookie")).isNull() }
    }

    @Test
    fun `the request carries no authorization header and a challenge is not answered`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_UNAUTHORIZED)
                .setHeader("WWW-Authenticate", "Basic realm=\"statements\""),
        )

        val response = cleartextClient.newCall(statementListRequest()).execute()

        assertThat(response.code).isEqualTo(HTTP_UNAUTHORIZED)
        assertThat(server.requestCount).isEqualTo(1)
        assertThat(server.takeRequest().getHeader("Authorization")).isNull()
    }

    @Test
    fun `a redirect is not followed`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_MOVED_TEMP)
                .setHeader("Location", server.url("/elsewhere.json")),
        )
        server.enqueue(MockResponse())

        val response = cleartextClient.newCall(statementListRequest()).execute()

        assertThat(response.code).isEqualTo(HTTP_MOVED_TEMP)
        assertThat(server.requestCount).isEqualTo(1)
    }

    @Test
    fun `cleartext is refused before any request is sent`() {
        assertThrows(UnknownServiceException::class.java) {
            client.newCall(statementListRequest()).execute()
        }

        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test
    fun `only tls 1_2 and 1_3 are negotiated`() {
        assertThat(client.connectionSpecs).containsExactly(ConnectionSpec.MODERN_TLS)
        assertThat(ConnectionSpec.MODERN_TLS.tlsVersions).containsExactly(TlsVersion.TLS_1_3, TlsVersion.TLS_1_2)
    }

    @Test
    fun `nothing is kept or answered between calls`() {
        assertThat(client.cache).isNull()
        assertThat(client.cookieJar).isSameInstanceAs(CookieJar.NO_COOKIES)
        assertThat(client.authenticator).isSameInstanceAs(Authenticator.NONE)
        assertThat(client.proxyAuthenticator).isSameInstanceAs(Authenticator.NONE)
        assertThat(client.followRedirects).isFalse()
        assertThat(client.followSslRedirects).isFalse()
        assertThat(client.interceptors).isEmpty()
        assertThat(client.networkInterceptors).isEmpty()
    }

    @Test
    fun `timeouts are short`() {
        assertThat(client.connectTimeoutMillis).isEqualTo(CONNECT_TIMEOUT_MILLIS)
        assertThat(client.readTimeoutMillis).isEqualTo(READ_TIMEOUT_MILLIS)
        assertThat(client.callTimeoutMillis).isEqualTo(CALL_TIMEOUT_MILLIS)
    }

    private fun statementListRequest() = Request.Builder().url(server.url(STATEMENT_LIST_PATH)).build()

    private companion object {
        private const val STATEMENT_LIST_PATH = "/.well-known/assetlinks.json"
        private const val CONNECT_TIMEOUT_MILLIS = 3_000
        private const val READ_TIMEOUT_MILLIS = 3_000
        private const val CALL_TIMEOUT_MILLIS = 5_000
    }
}
