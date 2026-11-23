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

import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.NO_STATEMENT
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.UNREACHABLE
import com.passbolt.mobile.android.assetlinks.StatementListFetch.Fetched
import com.passbolt.mobile.android.assetlinks.StatementListFetch.NotServed
import com.passbolt.mobile.android.assetlinks.StatementListFetch.Unreachable
import timber.log.Timber

class AssetLinksRepository internal constructor(
    private val assetLinksDataSource: AssetLinksDataSource,
    private val assetLinksLocalDataSource: AssetLinksLocalDataSource,
) {
    suspend fun verify(
        domain: String,
        packageName: String,
        certificateFingerprints: List<String>,
    ): AssetLinksVerdict {
        val statementListUrl = StatementListUrl.of(domain) ?: return refusedWithoutRequest()
        val key = VerificationKey(statementListUrl, packageName, certificateFingerprints.sorted())
        return cachedVerdict(key) ?: fetchedVerdict(key, packageName, certificateFingerprints)
    }

    private fun refusedWithoutRequest(): AssetLinksVerdict {
        Timber.d("[AssetLinks] Domain cannot carry a statement list, verdict %s", NO_STATEMENT)
        return NO_STATEMENT
    }

    private fun cachedVerdict(key: VerificationKey): AssetLinksVerdict? =
        assetLinksLocalDataSource
            .getVerdict(key)
            ?.also { Timber.d("[AssetLinks] Cached verdict %s", it) }

    private suspend fun fetchedVerdict(
        key: VerificationKey,
        packageName: String,
        certificateFingerprints: List<String>,
    ): AssetLinksVerdict {
        Timber.d("[AssetLinks] No cached verdict, fetching the statement list")
        val verdict =
            when (val fetch = assetLinksDataSource.fetchStatementList(key.statementListUrl)) {
                is Fetched -> AssetLinksStatements.verdict(fetch.statementListJson, packageName, certificateFingerprints)
                NotServed -> NO_STATEMENT
                Unreachable -> UNREACHABLE
            }
        if (verdict != UNREACHABLE) {
            assetLinksLocalDataSource.setVerdict(key, verdict)
        }
        Timber.d("[AssetLinks] Verdict %s", verdict)
        return verdict
    }
}
