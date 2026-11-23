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

package com.passbolt.mobile.android.initializers

import android.content.Context
import androidx.startup.Initializer
import leakcanary.LeakCanary
import shark.AndroidReferenceMatchers

@Suppress("unused")
class LeakCanaryInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        LeakCanary.config =
            LeakCanary.config.copy(
                referenceMatchers = AndroidReferenceMatchers.appDefaults + frameworkServiceStubLeaks(),
            )
    }

    private fun frameworkServiceStubLeaks() =
        listOf(
            "android.service.autofill.AutofillService\$1",
            "android.service.credentials.CredentialProviderService\$1",
        ).map { stubClassName ->
            AndroidReferenceMatchers.nativeGlobalVariableLeak(
                className = stubClassName,
                description = FRAMEWORK_SERVICE_STUB_LEAK_DESCRIPTION,
            )
        }

    override fun dependencies(): MutableList<Class<out Initializer<*>>> = mutableListOf()

    private companion object {
        private const val FRAMEWORK_SERVICE_STUB_LEAK_DESCRIPTION =
            "The framework's anonymous Binder stub keeps this\$0 to the destroyed service and stays referenced " +
                "from native code until system_server garbage-collects its proxy to the stub. " +
                "Same pattern as LeakCanary's DreamService entry: https://github.com/square/leakcanary/issues/2534"
    }
}
