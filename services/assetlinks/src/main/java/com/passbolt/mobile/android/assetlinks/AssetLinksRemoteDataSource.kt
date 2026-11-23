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

import com.passbolt.mobile.android.assetlinks.StatementListFetch.Fetched
import com.passbolt.mobile.android.assetlinks.StatementListFetch.NotServed
import com.passbolt.mobile.android.assetlinks.StatementListFetch.Unreachable
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.ResponseBody
import timber.log.Timber
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR
import java.net.UnknownHostException
import javax.net.ssl.SSLException

internal class AssetLinksRemoteDataSource(
    private val assetLinksApi: AssetLinksApi,
) : AssetLinksDataSource {
    override suspend fun fetchStatementList(url: HttpUrl): StatementListFetch =
        try {
            val response = assetLinksApi.statementList(url)
            if (response.isSuccessful) {
                response.body()?.let(::statementList) ?: NotServed
            } else {
                failedFetch(response.code())
            }
        } catch (exception: IOException) {
            Timber.w("[AssetLinks] Statement list could not be fetched: %s", failureCategory(exception))
            Unreachable
        }

    private fun failedFetch(code: Int): StatementListFetch =
        if (code >= HTTP_INTERNAL_ERROR) {
            Timber.w("[AssetLinks] Statement list request failed with HTTP %d", code)
            Unreachable
        } else {
            Timber.d("[AssetLinks] Statement list is not served (HTTP %d)", code)
            NotServed
        }

    private fun statementList(body: ResponseBody): StatementListFetch =
        body.use {
            if (!isJson(body.contentType())) {
                Timber.d("[AssetLinks] Statement list is not served as JSON")
                NotServed
            } else if (exceedsSizeCap(body)) {
                Timber.d("[AssetLinks] Statement list exceeds the size cap")
                NotServed
            } else {
                Fetched(body.source().readUtf8())
            }
        }

    private fun isJson(contentType: MediaType?) =
        contentType != null && contentType.type == JSON_TYPE && contentType.subtype == JSON_SUBTYPE

    private fun exceedsSizeCap(body: ResponseBody) =
        body.contentLength() > MAX_STATEMENT_LIST_BYTES || body.source().request(MAX_STATEMENT_LIST_BYTES + 1)

    private fun failureCategory(exception: IOException) =
        when (exception) {
            is SSLException -> "TLS failure"
            is UnknownHostException -> "name resolution failure"
            is InterruptedIOException -> "timeout"
            is ConnectException -> "connection refused"
            else -> "connection failure"
        }

    private companion object {
        private const val MAX_STATEMENT_LIST_BYTES = 128L * 1024
        private const val JSON_TYPE = "application"
        private const val JSON_SUBTYPE = "json"
    }
}
