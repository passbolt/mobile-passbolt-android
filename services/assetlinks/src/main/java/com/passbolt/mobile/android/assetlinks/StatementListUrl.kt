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

import okhttp3.HttpUrl

internal object StatementListUrl {
    private const val HTTPS = "https"
    private const val STATEMENT_LIST_PATH = "/.well-known/assetlinks.json"
    private const val PORT_SEPARATOR = ':'
    private const val IPV6_LITERAL_START = '['
    private const val MIN_PORT = 1
    private const val MAX_PORT = 65_535
    private val portRange = MIN_PORT..MAX_PORT

    fun of(domain: String): HttpUrl? {
        val host = domain.substringBefore(PORT_SEPARATOR)
        val hasPort = domain.contains(PORT_SEPARATOR)
        val port = if (hasPort) domain.substringAfter(PORT_SEPARATOR).toIntOrNull() else null
        return if (canCarryStatementList(domain, host, hasPort, port)) httpsUrl(host, port) else null
    }

    private fun canCarryStatementList(
        domain: String,
        host: String,
        hasPort: Boolean,
        port: Int?,
    ): Boolean =
        !domain.startsWith(IPV6_LITERAL_START) &&
            domain.count { it == PORT_SEPARATOR } <= 1 &&
            !isIpv4Literal(host) &&
            (!hasPort || port in portRange)

    private fun isIpv4Literal(host: String) = host.isNotEmpty() && host.all { it.isDigit() || it == '.' }

    private fun httpsUrl(
        host: String,
        port: Int?,
    ): HttpUrl? =
        try {
            HttpUrl
                .Builder()
                .scheme(HTTPS)
                .host(host)
                .apply { if (port != null) port(port) }
                .encodedPath(STATEMENT_LIST_PATH)
                .build()
        } catch (_: IllegalArgumentException) {
            null
        }
}
