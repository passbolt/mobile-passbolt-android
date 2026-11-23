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

import java.security.KeyStore
import java.util.Collections
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

internal object SystemCertificateTrust {
    private const val ANDROID_CA_STORE = "AndroidCAStore"
    private const val SYSTEM_ALIAS_PREFIX = "system:"
    private const val TLS = "TLS"

    fun trustManager(): X509TrustManager {
        val androidCaStore = KeyStore.getInstance(ANDROID_CA_STORE).apply { load(null) }
        val systemCertificates = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null) }
        Collections
            .list(androidCaStore.aliases())
            .filter { it.startsWith(SYSTEM_ALIAS_PREFIX) }
            .forEach { alias -> systemCertificates.setCertificateEntry(alias, androidCaStore.getCertificate(alias)) }
        return TrustManagerFactory
            .getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(systemCertificates) }
            .trustManagers
            .filterIsInstance<X509TrustManager>()
            .first()
    }

    fun sslSocketFactory(trustManager: X509TrustManager): SSLSocketFactory =
        SSLContext
            .getInstance(TLS)
            .apply { init(null, arrayOf(trustManager), null) }
            .socketFactory
}
