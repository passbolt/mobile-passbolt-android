package com.passbolt.mobile.android.common.localnetwork

import android.Manifest.permission.ACCESS_LOCAL_NETWORK
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi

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

class AndroidLocalNetworkPermissionProvider(
    private val appContext: Context,
    private val localNetworkClassifier: LocalNetworkClassifier,
) : LocalNetworkPermissionProvider {
    override suspend fun shouldRequestLocalNetworkPermission(serverUrl: String): Boolean =
        isLocalNetworkPermissionEnforced() &&
            !isLocalNetworkPermissionGranted() &&
            localNetworkClassifier.isLocalNetworkUrl(serverUrl)

    private fun isLocalNetworkPermissionEnforced() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN

    @RequiresApi(Build.VERSION_CODES.CINNAMON_BUN)
    private fun isLocalNetworkPermissionGranted() =
        appContext.checkSelfPermission(ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
}
