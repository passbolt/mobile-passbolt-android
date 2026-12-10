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

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import org.junit.Test

class PasswordRequestTargetMappingTest {
    @Test
    fun `a privileged browser gives its web origin, which is also the uri`() {
        val target = Browser("https://login.example.com").toPasswordRequestTarget()

        assertThat(target).isEqualTo(WebOrigin("https://login.example.com"))
        assertThat(target.uri).isEqualTo("https://login.example.com")
    }

    @Test
    fun `a native app gives its package, the uri is the android app uri of that package`() {
        val target = NativeApp("com.example.app", "apk-key-hash").toPasswordRequestTarget()

        assertThat(target).isEqualTo(AndroidApp("com.example.app"))
        assertThat(target.uri).isEqualTo("androidapp://com.example.app")
    }
}
