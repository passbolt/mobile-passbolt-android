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

package com.passbolt.mobile.android.feature.credentialmanager

import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import java.util.Locale

class PasswordSearchTextProvider {
    fun provide(target: PasswordRequestTarget): String =
        when (target) {
            is WebOrigin -> words(searchedHostPart(target.origin))
            is AndroidApp -> words("$ANDROID_APP_WORD$WORD_SEPARATOR${target.packageName}")
        }

    private fun searchedHostPart(origin: String): String {
        val host = originHost(origin) ?: return origin
        val labels = host.split(LABEL_SEPARATOR).filter { it.isNotEmpty() }
        return if (isIpLiteral(host, labels)) {
            host
        } else {
            labels.takeLast(SEARCHED_LABELS).joinToString(WORD_SEPARATOR)
        }
    }

    private fun isIpLiteral(
        host: String,
        labels: List<String>,
    ): Boolean = host.contains(IPV6_SEPARATOR) || labels.lastOrNull()?.all { it.isDigit() } == true

    private fun words(text: String): String =
        LETTER_AND_DIGIT_RUNS
            .findAll(text.lowercase(Locale.ROOT))
            .joinToString(WORD_SEPARATOR) { it.value }

    private companion object {
        private const val ANDROID_APP_WORD = "androidapp"
        private const val WORD_SEPARATOR = " "
        private const val LABEL_SEPARATOR = "."
        private const val IPV6_SEPARATOR = ":"
        private const val SEARCHED_LABELS = 2
        private val LETTER_AND_DIGIT_RUNS = Regex("[\\p{L}\\p{N}]+")
    }
}
