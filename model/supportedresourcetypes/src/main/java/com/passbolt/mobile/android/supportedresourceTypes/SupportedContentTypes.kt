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

import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordAndDescription
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordDescriptionTotp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.Totp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5CustomFields
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5DefaultWithTotp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Note
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PinCodeStandalone
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5TotpStandalone

private const val PASSWORD_STRING_SLUG = "password-string"
private const val PASSWORD_AND_DESCRIPTION_SLUG = "password-and-description"
private const val TOTP_SLUG = "totp"
private const val PASSWORD_DESCRIPTION_TOTP_SLUG = "password-description-totp"
private const val V5_TOTP_STANDALONE_SLUG = "v5-totp-standalone"
private const val V5_DEFAULT_SLUG = "v5-default"
private const val V5_DEFAULT_WITH_TOTP = "v5-default-with-totp"
private const val V5_PASSWORD_STRING_SLUG = "v5-password-string"
private const val V5_CUSTOM_FIELDS = "v5-custom-fields"
private const val V5_NOTE = "v5-note"
private const val V5_PIN_CODE_SLUG = "v5-pin-code"
private const val V5_PASSKEY_SLUG = "v5-passkey"

sealed class ContentType(
    val slug: String,
) {
    data object PasswordString : ContentType(PASSWORD_STRING_SLUG)

    data object PasswordAndDescription : ContentType(PASSWORD_AND_DESCRIPTION_SLUG)

    data object Totp : ContentType(TOTP_SLUG)

    data object PasswordDescriptionTotp : ContentType(PASSWORD_DESCRIPTION_TOTP_SLUG)

    data object V5TotpStandalone : ContentType(V5_TOTP_STANDALONE_SLUG)

    data object V5Default : ContentType(V5_DEFAULT_SLUG)

    data object V5DefaultWithTotp : ContentType(V5_DEFAULT_WITH_TOTP)

    data object V5PasswordString : ContentType(V5_PASSWORD_STRING_SLUG)

    data object V5CustomFields : ContentType(V5_CUSTOM_FIELDS)

    data object V5Note : ContentType(V5_NOTE)

    data object V5PinCodeStandalone : ContentType(V5_PIN_CODE_SLUG)

    data object V5Passkey : ContentType(V5_PASSKEY_SLUG)

    fun isSimplePassword() = this == PasswordString || this == V5PasswordString

    fun isStandalonePinCode() = this == V5PinCodeStandalone

    fun isPasskey() = this == V5Passkey

    fun isV5() = this.slug in SupportedContentTypes.v5Slugs

    fun hasTotp() =
        this in
            setOf(
                Totp,
                PasswordDescriptionTotp,
                V5TotpStandalone,
                V5DefaultWithTotp,
            )

    fun hasNote() =
        this in
            setOf(
                PasswordAndDescription,
                PasswordDescriptionTotp,
                V5Default,
                V5DefaultWithTotp,
                V5Note,
                V5PinCodeStandalone,
            )

    fun hasMetadataDescription() =
        this in
            setOf(
                PasswordString,
                V5PasswordString,
                V5Default,
                V5DefaultWithTotp,
                V5TotpStandalone,
                V5CustomFields,
                V5Note,
                V5PinCodeStandalone,
                V5Passkey,
            )

    fun hasPinCode() = this == V5PinCodeStandalone

    fun hasPassword() =
        this in
            setOf(
                PasswordString,
                PasswordAndDescription,
                PasswordDescriptionTotp,
                V5Default,
                V5DefaultWithTotp,
                V5PasswordString,
            )

    fun hasUsername() =
        this in
            setOf(
                PasswordString,
                PasswordAndDescription,
                PasswordDescriptionTotp,
                V5Default,
                V5DefaultWithTotp,
                V5PasswordString,
                V5Passkey,
            )

    fun hasCustomFields() =
        this in
            setOf(
                V5Default,
                V5DefaultWithTotp,
                V5CustomFields,
            )

    companion object {
        fun fromSlug(slug: String): ContentType =
            when (slug) {
                PASSWORD_STRING_SLUG -> PasswordString
                PASSWORD_AND_DESCRIPTION_SLUG -> PasswordAndDescription
                TOTP_SLUG -> Totp
                PASSWORD_DESCRIPTION_TOTP_SLUG -> PasswordDescriptionTotp
                V5_TOTP_STANDALONE_SLUG -> V5TotpStandalone
                V5_DEFAULT_SLUG -> V5Default
                V5_DEFAULT_WITH_TOTP -> V5DefaultWithTotp
                V5_PASSWORD_STRING_SLUG -> V5PasswordString
                V5_CUSTOM_FIELDS -> V5CustomFields
                V5_NOTE -> V5Note
                V5_PIN_CODE_SLUG -> V5PinCodeStandalone
                V5_PASSKEY_SLUG -> V5Passkey
                else -> throw IllegalArgumentException("Unsupported content type slug: $slug")
            }
    }
}

object SupportedContentTypes {
    val homeSlugs =
        setOf(
            PasswordString,
            PasswordAndDescription,
            PasswordDescriptionTotp,
            V5PasswordString,
            V5Default,
            V5DefaultWithTotp,
            Totp,
            PasswordDescriptionTotp,
            V5TotpStandalone,
            V5DefaultWithTotp,
            V5CustomFields,
            V5Note,
            V5PinCodeStandalone,
            V5Passkey,
        ).map { it.slug }.toSet()

    val autofillSlugs =
        homeSlugs - setOf(V5PinCodeStandalone.slug, V5CustomFields.slug, V5Note.slug, V5Passkey.slug)

    val passwordSlugs =
        setOf(
            PasswordString,
            PasswordAndDescription,
            PasswordDescriptionTotp,
            V5Default,
            V5DefaultWithTotp,
            V5PasswordString,
        ).map { it.slug }.toSet()

    val totpSlugs =
        setOf(
            Totp,
            PasswordDescriptionTotp,
            V5TotpStandalone,
            V5DefaultWithTotp,
        ).map { it.slug }.toSet()

    val allSlugs = homeSlugs + totpSlugs

    val v4Slugs =
        setOf(
            PasswordString,
            PasswordAndDescription,
            PasswordDescriptionTotp,
            Totp,
        ).map { it.slug }.toSet()

    val v5Slugs =
        setOf(
            V5Default,
            V5PasswordString,
            V5DefaultWithTotp,
            V5TotpStandalone,
            V5CustomFields,
            V5Note,
            V5PinCodeStandalone,
            V5Passkey,
        ).map { it.slug }.toSet()

    val resourcesSlugsSupportingExpiry =
        setOf(
            PasswordString,
            PasswordAndDescription,
            PasswordDescriptionTotp,
            V5PasswordString,
            V5Default,
            V5DefaultWithTotp,
            V5CustomFields,
            V5Note,
            V5PinCodeStandalone,
            V5Passkey,
        )

    val resourcesSlugsWithDefaultExpiryOnCreate = resourcesSlugsSupportingExpiry - V5Passkey
}
