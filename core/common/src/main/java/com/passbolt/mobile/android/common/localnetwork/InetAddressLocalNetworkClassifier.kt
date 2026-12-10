package com.passbolt.mobile.android.common.localnetwork

import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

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

class InetAddressLocalNetworkClassifier(
    coroutineLaunchContext: CoroutineLaunchContext,
    private val resolveHost: suspend (String) -> List<InetAddress> = { InetAddress.getAllByName(it).toList() },
) : LocalNetworkClassifier {
    private val resolverScope = CoroutineScope(SupervisorJob() + coroutineLaunchContext.io)

    override suspend fun isLocalNetworkUrl(serverUrl: String): Boolean {
        val host = parseHost(serverUrl)
        return when {
            host.isNullOrBlank() -> {
                Timber.w("Could not parse a host from the server url; skipping the local network check")
                false
            }
            host.endsWith(MDNS_SUFFIX, ignoreCase = true) -> true
            else -> resolveAddresses(host).any(::isLocalNetworkAddress)
        }
    }

    private fun parseHost(serverUrl: String): String? =
        runCatching { URI(serverUrl).host }
            .getOrNull()
            ?.removeSurrounding("[", "]")

    private suspend fun resolveAddresses(host: String): List<InetAddress> =
        withTimeoutOrNull(RESOLVE_TIMEOUT_MILLIS) {
            resolverScope.async { resolveHostOrEmpty(host) }.await()
        } ?: run {
            Timber.w("Resolving the server host timed out; assuming it is not on the local network")
            emptyList()
        }

    private suspend fun resolveHostOrEmpty(host: String): List<InetAddress> =
        runCatching { resolveHost(host) }
            .onFailure { Timber.w("Could not resolve the server host for the local network check") }
            .getOrDefault(emptyList())

    private fun isLocalNetworkAddress(address: InetAddress): Boolean =
        address.isSiteLocalAddress ||
            address.isLinkLocalAddress ||
            when (address) {
                is Inet4Address -> address.isCarrierGradeNat()
                is Inet6Address -> address.isUniqueLocal()
                else -> false
            }

    private fun Inet4Address.isCarrierGradeNat(): Boolean =
        address[0].toUByte().toInt() == CGNAT_FIRST_OCTET &&
            address[1].toUByte().toInt() in CGNAT_SECOND_OCTET_MIN..CGNAT_SECOND_OCTET_MAX

    private fun Inet6Address.isUniqueLocal(): Boolean = (address[0].toUByte().toInt() and UNIQUE_LOCAL_PREFIX_MASK) == UNIQUE_LOCAL_PREFIX
}

private const val MDNS_SUFFIX = ".local"
private const val RESOLVE_TIMEOUT_MILLIS = 2_000L
private const val CGNAT_FIRST_OCTET = 100
private const val CGNAT_SECOND_OCTET_MIN = 64
private const val CGNAT_SECOND_OCTET_MAX = 127
private const val UNIQUE_LOCAL_PREFIX_MASK = 0xFE
private const val UNIQUE_LOCAL_PREFIX = 0xFC
