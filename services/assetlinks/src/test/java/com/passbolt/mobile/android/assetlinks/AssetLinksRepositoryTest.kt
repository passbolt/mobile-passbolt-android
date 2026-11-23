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
import com.passbolt.mobile.android.assetlinks.AssetLinksLocalDataSource.Companion.MAX_CACHED_VERDICTS
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.MATCHED
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.MISMATCH
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.NO_STATEMENT
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.UNREACHABLE
import com.passbolt.mobile.android.assetlinks.StatementListFetch.Fetched
import com.passbolt.mobile.android.assetlinks.StatementListFetch.NotServed
import com.passbolt.mobile.android.assetlinks.StatementListFetch.Unreachable
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl
import org.junit.Test

class AssetLinksRepositoryTest {
    private val fetchedUrls = mutableListOf<HttpUrl>()
    private var nextFetch: StatementListFetch = Fetched(MATCHING_STATEMENT_LIST)

    private val repository =
        AssetLinksRepository(
            object : AssetLinksDataSource {
                override suspend fun fetchStatementList(url: HttpUrl): StatementListFetch {
                    fetchedUrls += url
                    return nextFetch
                }
            },
            AssetLinksLocalDataSource(),
        )

    @Test
    fun `fetches the statement list from the domain over https`() =
        runTest {
            val verdict = repository.verify(DOMAIN, PACKAGE_NAME, listOf(FINGERPRINT))

            assertThat(verdict).isEqualTo(MATCHED)
            assertThat(fetchedUrls.map { it.toString() }).containsExactly("https://example.com/.well-known/assetlinks.json")
        }

    @Test
    fun `keeps the port of the domain`() =
        runTest {
            repository.verify("example.com:8443", PACKAGE_NAME, listOf(FINGERPRINT))

            assertThat(fetchedUrls.map { it.toString() }).containsExactly("https://example.com:8443/.well-known/assetlinks.json")
        }

    @Test
    fun `a statement list without the caller is a mismatch`() =
        runTest {
            val verdict = repository.verify(DOMAIN, "com.example.other", listOf(FINGERPRINT))

            assertThat(verdict).isEqualTo(MISMATCH)
        }

    @Test
    fun `a statement list that is not served is no statement`() =
        runTest {
            nextFetch = NotServed

            assertThat(repository.verify(DOMAIN, PACKAGE_NAME, listOf(FINGERPRINT))).isEqualTo(NO_STATEMENT)
        }

    @Test
    fun `caches definitive verdicts for the same domain, package and certificates`() =
        runTest {
            nextFetch = NotServed

            repeat(2) { repository.verify(DOMAIN, PACKAGE_NAME, listOf(FINGERPRINT)) }

            assertThat(fetchedUrls).hasSize(1)
        }

    @Test
    fun `shares the cached verdict between spellings of one domain`() =
        runTest {
            repository.verify("Example.COM", PACKAGE_NAME, listOf(FINGERPRINT))

            val verdict = repository.verify(DOMAIN, PACKAGE_NAME, listOf(FINGERPRINT))

            assertThat(verdict).isEqualTo(MATCHED)
            assertThat(fetchedUrls).hasSize(1)
        }

    @Test
    fun `does not cache an unreachable verdict`() =
        runTest {
            nextFetch = Unreachable
            val first = repository.verify(DOMAIN, PACKAGE_NAME, listOf(FINGERPRINT))
            nextFetch = Fetched(MATCHING_STATEMENT_LIST)

            val second = repository.verify(DOMAIN, PACKAGE_NAME, listOf(FINGERPRINT))

            assertThat(first).isEqualTo(UNREACHABLE)
            assertThat(second).isEqualTo(MATCHED)
            assertThat(fetchedUrls).hasSize(2)
        }

    @Test
    fun `does not share a cached verdict with another certificate`() =
        runTest {
            repository.verify(DOMAIN, PACKAGE_NAME, listOf(FINGERPRINT))

            val verdict = repository.verify(DOMAIN, PACKAGE_NAME, listOf(OTHER_FINGERPRINT))

            assertThat(verdict).isEqualTo(MISMATCH)
            assertThat(fetchedUrls).hasSize(2)
        }

    @Test
    fun `keeps the most recently used verdicts up to the cache bound`() =
        runTest {
            nextFetch = NotServed
            val domains = (1..MAX_CACHED_VERDICTS).map { "site$it.example.com" }
            domains.forEach { repository.verify(it, PACKAGE_NAME, listOf(FINGERPRINT)) }
            assertThat(fetchedUrls).hasSize(MAX_CACHED_VERDICTS)

            repository.verify(domains.first(), PACKAGE_NAME, listOf(FINGERPRINT))
            assertThat(fetchedUrls).hasSize(MAX_CACHED_VERDICTS)

            repository.verify("overflow.example.com", PACKAGE_NAME, listOf(FINGERPRINT))
            assertThat(fetchedUrls).hasSize(MAX_CACHED_VERDICTS + 1)

            repository.verify(domains.first(), PACKAGE_NAME, listOf(FINGERPRINT))
            assertThat(fetchedUrls).hasSize(MAX_CACHED_VERDICTS + 1)

            repository.verify(domains[1], PACKAGE_NAME, listOf(FINGERPRINT))
            assertThat(fetchedUrls).hasSize(MAX_CACHED_VERDICTS + 2)
        }

    @Test
    fun `refuses ip address literals without fetching`() =
        runTest {
            listOf("10.0.2.2", "10.0.2.2:8443", "[::1]", "[2001:db8::1]:8443", "2001:db8::1").forEach { domain ->
                assertThat(repository.verify(domain, PACKAGE_NAME, listOf(FINGERPRINT))).isEqualTo(NO_STATEMENT)
            }
            assertThat(fetchedUrls).isEmpty()
        }

    @Test
    fun `refuses malformed domains without fetching`() =
        runTest {
            listOf("exa mple.com", "example.com/path", "", "example.com:", "example.com:0", "example.com:65536").forEach { domain ->
                assertThat(repository.verify(domain, PACKAGE_NAME, listOf(FINGERPRINT))).isEqualTo(NO_STATEMENT)
            }
            assertThat(fetchedUrls).isEmpty()
        }

    private companion object {
        private const val DOMAIN = "example.com"
        private const val PACKAGE_NAME = "com.example.app"
        private const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        private const val OTHER_FINGERPRINT =
            "00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF"
        private const val MATCHING_STATEMENT_LIST = """
            [{
              "relation": ["delegate_permission/common.get_login_creds"],
              "target": {
                "namespace": "android_app",
                "package_name": "$PACKAGE_NAME",
                "sha256_cert_fingerprints": ["$FINGERPRINT"]
              }
            }]
            """
    }
}
