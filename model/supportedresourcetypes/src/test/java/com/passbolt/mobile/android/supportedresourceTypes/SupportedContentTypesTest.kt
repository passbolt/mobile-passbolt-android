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

package com.passbolt.mobile.android.supportedresourceTypes

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import org.junit.Test

class SupportedContentTypesTest {
    @Test
    fun `v5-passkey slug resolves to the passkey content type`() {
        assertThat(V5Passkey.slug).isEqualTo("v5-passkey")
        assertThat(ContentType.fromSlug("v5-passkey")).isEqualTo(V5Passkey)
    }

    @Test
    fun `passkey is listed on home and among all and v5 slugs`() {
        assertThat(SupportedContentTypes.homeSlugs).contains(V5Passkey.slug)
        assertThat(SupportedContentTypes.allSlugs).contains(V5Passkey.slug)
        assertThat(SupportedContentTypes.v5Slugs).contains(V5Passkey.slug)
        assertThat(SupportedContentTypes.v4Slugs).doesNotContain(V5Passkey.slug)
    }

    @Test
    fun `passkey is excluded from autofill slugs`() {
        assertThat(SupportedContentTypes.autofillSlugs).doesNotContain(V5Passkey.slug)
    }

    @Test
    fun `password slugs are exactly the content types that hold a password`() {
        assertThat(SupportedContentTypes.passwordSlugs)
            .containsExactly(
                "password-string",
                "password-and-description",
                "password-description-totp",
                "v5-default",
                "v5-default-with-totp",
                "v5-password-string",
            )
    }

    @Test
    fun `passkey is excluded from totp slugs`() {
        assertThat(SupportedContentTypes.totpSlugs).doesNotContain(V5Passkey.slug)
    }

    @Test
    fun `passkey is included in types supporting expiry`() {
        assertThat(SupportedContentTypes.resourcesSlugsSupportingExpiry).contains(V5Passkey)
    }

    @Test
    fun `passkey is the only type supporting expiry that gets no default expiry on create`() {
        assertThat(SupportedContentTypes.resourcesSlugsWithDefaultExpiryOnCreate)
            .containsExactlyElementsIn(SupportedContentTypes.resourcesSlugsSupportingExpiry.filterNot { it == V5Passkey })
    }

    @Test
    fun `passkey carries username and metadata description and no other secret`() {
        assertThat(V5Passkey.isPasskey()).isTrue()
        assertThat(V5Passkey.isV5()).isTrue()
        assertThat(V5Passkey.hasUsername()).isTrue()
        assertThat(V5Passkey.hasMetadataDescription()).isTrue()
        assertThat(V5Passkey.hasPassword()).isFalse()
        assertThat(V5Passkey.hasTotp()).isFalse()
        assertThat(V5Passkey.hasNote()).isFalse()
        assertThat(V5Passkey.hasPinCode()).isFalse()
        assertThat(V5Passkey.hasCustomFields()).isFalse()
        assertThat(V5Passkey.isSimplePassword()).isFalse()
        assertThat(V5Passkey.isStandalonePinCode()).isFalse()
    }
}
