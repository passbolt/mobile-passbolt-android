/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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

package com.passbolt.mobile.android.data.featureflags.datasource.local

internal object StorageConstants {
    const val PRIVACY_POLICY_KEY = "PRIVACY_POLICY_KEY"
    const val TERMS_AND_CONDITIONS_KEY = "TERMS_AND_CONDITIONS_KEY"
    const val PREVIEW_PASSWORD_KEY = "PREVIEW_PASSWORD_KEY"
    const val FOLDERS_KEY = "FOLDERS_KEY"
    const val TAGS_KEY = "TAGS_KEY"
    const val TOTP_KEY = "TOTP_KEY"
    const val RBAC_KEY = "RBAC_KEY"
    const val PASSWORD_EXPIRY_KEY = "PASSWORD_EXPIRY_KEY"
    const val PASSWORD_POLICIES_KEY = "PASSWORD_POLICIES_KEY"
    const val PASSWORD_POLICIES_UPDATE_KEY = "PASSWORD_POLICIES_UPDATE_KEY"
    const val V5_METADATA = "V5_METADATA"
    const val PASSKEY_PROVIDER_KEY = "PASSKEY_PROVIDER_KEY"
}
