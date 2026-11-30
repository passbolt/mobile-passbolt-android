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

package com.passbolt.mobile.android.domain.secrets.parser

import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.serializers.gson.validation.JsonSchemaValidationRunner
import com.passbolt.mobile.android.serializers.validationwrapper.PlainSecretValidationWrapper
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.ui.DecryptedSecretOrError
import timber.log.Timber

class SecretParser(
    private val secretValidationRunner: JsonSchemaValidationRunner,
    private val secretTypeMarkerValidator: SecretTypeMarkerValidator,
) {
    suspend fun parseSecret(
        slug: String,
        decryptedSecret: String,
    ): DecryptedSecretOrError<SecretJsonModel> =
        try {
            if (secretTypeMarkerValidator.isSecretOfResourceType(ContentType.fromSlug(slug), decryptedSecret)) {
                parseSecretOfResourceType(slug, decryptedSecret)
            } else {
                DecryptedSecretOrError.Error.ValidationError("Secret does not belong to $slug resource type")
            }
        } catch (_: Exception) {
            val errorMessage = "Error during secret parsing in $slug resource type"
            Timber.e(errorMessage)
            DecryptedSecretOrError.Error.ParsingError(errorMessage)
        }

    // in case of simple password the backend returns a string (not a json string)
    private suspend fun parseSecretOfResourceType(
        slug: String,
        decryptedSecret: String,
    ): DecryptedSecretOrError<SecretJsonModel> =
        if (secretValidationRunner.isSecretValid(
                PlainSecretValidationWrapper(decryptedSecret, ContentType.fromSlug(slug)).validationPlainSecret,
                slug,
            )
        ) {
            val parsedSecret = SecretJsonModel(decryptedSecret)
            DecryptedSecretOrError.DecryptedSecret(parsedSecret)
        } else {
            val errorMessage = "Invalid secret in $slug resource type"
            Timber.e(errorMessage)
            DecryptedSecretOrError.Error.ValidationError(errorMessage)
        }
}
