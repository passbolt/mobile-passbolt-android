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
import com.passbolt.mobile.android.assetlinks.StatementListFetch.Fetched
import com.passbolt.mobile.android.assetlinks.StatementListFetch.NotServed
import com.passbolt.mobile.android.assetlinks.StatementListFetch.Unreachable
import kotlinx.coroutines.test.runTest
import okhttp3.ConnectionSpec
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Test
import retrofit2.Retrofit
import java.net.HttpURLConnection.HTTP_BAD_GATEWAY
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR
import java.net.HttpURLConnection.HTTP_MOVED_TEMP
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_UNAVAILABLE
import java.time.Duration

class AssetLinksRemoteDataSourceTest {
    private val server = MockWebServer()

    private val dataSource =
        AssetLinksRemoteDataSource(
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .callFactory(
                    AssetLinksHttpPolicy
                        .clientBuilder()
                        .connectionSpecs(listOf(ConnectionSpec.CLEARTEXT))
                        .readTimeout(Duration.ofMillis(READ_TIMEOUT_MILLIS))
                        .build(),
                ).build()
                .create(AssetLinksApi::class.java),
        )

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `returns a statement list served as json`() =
        runTest {
            server.enqueue(jsonResponse(STATEMENT_LIST))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(Fetched(STATEMENT_LIST))
        }

    @Test
    fun `fetches the statement list path with a plain get`() =
        runTest {
            server.enqueue(jsonResponse(STATEMENT_LIST))

            dataSource.fetchStatementList(statementListUrl())

            val request = server.takeRequest()
            assertThat(request.method).isEqualTo("GET")
            assertThat(request.path).isEqualTo(STATEMENT_LIST_PATH)
        }

    @Test
    fun `accepts a json content type with a charset parameter`() =
        runTest {
            server.enqueue(MockResponse().setHeader(CONTENT_TYPE, "application/json; charset=utf-8").setBody(STATEMENT_LIST))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(Fetched(STATEMENT_LIST))
        }

    @Test
    fun `a statement list served as another content type is not served`() =
        runTest {
            listOf("text/html", "text/plain", "application/octet-stream", "text/json").forEach { contentType ->
                server.enqueue(MockResponse().setHeader(CONTENT_TYPE, contentType).setBody(STATEMENT_LIST))

                assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(NotServed)
            }
        }

    @Test
    fun `a statement list served without a content type is not served`() =
        runTest {
            server.enqueue(MockResponse().setBody(STATEMENT_LIST))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(NotServed)
        }

    @Test
    fun `a missing statement list is not served`() =
        runTest {
            server.enqueue(MockResponse().setResponseCode(HTTP_NOT_FOUND))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(NotServed)
        }

    @Test
    fun `redirects are not followed`() =
        runTest {
            server.enqueue(
                MockResponse()
                    .setResponseCode(HTTP_MOVED_TEMP)
                    .setHeader("Location", server.url("/elsewhere.json")),
            )
            server.enqueue(jsonResponse(STATEMENT_LIST))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(NotServed)
            assertThat(server.requestCount).isEqualTo(1)
        }

    @Test
    fun `a server error is unreachable`() =
        runTest {
            listOf(HTTP_INTERNAL_ERROR, HTTP_BAD_GATEWAY, HTTP_UNAVAILABLE).forEach { code ->
                server.enqueue(MockResponse().setResponseCode(code))

                assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(Unreachable)
            }
        }

    @Test
    fun `a statement list at the size cap is served`() =
        runTest {
            val statementList = "a".repeat(SIZE_CAP_BYTES)
            server.enqueue(jsonResponse(statementList))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(Fetched(statementList))
        }

    @Test
    fun `a statement list above the size cap is not served`() =
        runTest {
            server.enqueue(jsonResponse("a".repeat(SIZE_CAP_BYTES + 1)))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(NotServed)
        }

    @Test
    fun `a chunked statement list above the size cap is not served`() =
        runTest {
            server.enqueue(
                MockResponse()
                    .setHeader(CONTENT_TYPE, JSON)
                    .setChunkedBody("a".repeat(SIZE_CAP_BYTES + 1), CHUNK_BYTES),
            )

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(NotServed)
        }

    @Test
    fun `a dropped connection is unreachable`() =
        runTest {
            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(Unreachable)
        }

    @Test
    fun `a silent server is unreachable`() =
        runTest {
            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

            assertThat(dataSource.fetchStatementList(statementListUrl())).isEqualTo(Unreachable)
        }

    private fun statementListUrl() = server.url(STATEMENT_LIST_PATH)

    private fun jsonResponse(body: String) = MockResponse().setHeader(CONTENT_TYPE, JSON).setBody(body)

    private companion object {
        private const val STATEMENT_LIST_PATH = "/.well-known/assetlinks.json"
        private const val STATEMENT_LIST = """[{"relation": [], "target": {}}]"""
        private const val CONTENT_TYPE = "Content-Type"
        private const val JSON = "application/json"
        private const val SIZE_CAP_BYTES = 128 * 1024
        private const val CHUNK_BYTES = 1024
        private const val READ_TIMEOUT_MILLIS = 500L
    }
}
