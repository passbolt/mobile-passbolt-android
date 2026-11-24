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
import com.google.common.truth.Truth.assertWithMessage
import com.passbolt.mobile.android.common.urimatcher.AutofillUriMatcher
import com.passbolt.mobile.android.commontest.urimatcher.TestPublicSuffixChecker
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import org.junit.Test
import java.time.ZonedDateTime

class PasswordMatcherTest {
    private val matcher = PasswordMatcher(AutofillUriMatcher(TestPublicSuffixChecker()))

    @Test
    fun `a web origin matches a uri of the same host`() {
        val candidate = candidate(uris = listOf("https://example.com"))

        assertThat(matcher.matches(candidate, criteria(WebOrigin("https://example.com")))).isTrue()
    }

    @Test
    fun `a web origin matches a uri of a parent domain but not of a subdomain`() {
        val parent = candidate(uris = listOf("https://example.com"))
        val subdomain = candidate(uris = listOf("https://login.example.com"))

        assertThat(matcher.matches(parent, criteria(WebOrigin("https://login.example.com")))).isTrue()
        assertThat(matcher.matches(subdomain, criteria(WebOrigin("https://example.com")))).isFalse()
    }

    @Test
    fun `a web origin does not match a uri of another scheme`() {
        val candidate = candidate(uris = listOf("http://example.com"))

        assertThat(matcher.matches(candidate, criteria(WebOrigin("https://example.com")))).isFalse()
    }

    @Test
    fun `a web origin does not match a uri of a look-alike host`() {
        val candidate = candidate(uris = listOf("https://example.com"))

        listOf(
            "https://example.com.attacker.com",
            "https://attacker-example.com",
            "https://notexample.com",
            "https://example.org",
        ).forEach { origin ->
            assertWithMessage(origin).that(matcher.matches(candidate, criteria(WebOrigin(origin)))).isFalse()
        }
    }

    @Test
    fun `one matching uri among several is enough`() {
        val candidate = candidate(uris = listOf("https://other.org", "https://example.com"))

        assertThat(matcher.matches(candidate, criteria(WebOrigin("https://example.com")))).isTrue()
    }

    @Test
    fun `a candidate without uris matches nothing`() {
        val candidate = candidate(uris = emptyList())

        assertThat(matcher.matches(candidate, criteria(WebOrigin("https://example.com")))).isFalse()
        assertThat(matcher.matches(candidate, criteria(AndroidApp("com.example.app")))).isFalse()
    }

    @Test
    fun `an android app matches its exact uri only`() {
        val candidate = candidate(uris = listOf("androidapp://com.example.app"))

        assertThat(matcher.matches(candidate, criteria(AndroidApp("com.example.app")))).isTrue()
        assertThat(matcher.matches(candidate, criteria(AndroidApp("com.example.other")))).isFalse()
    }

    @Test
    fun `a package that is a prefix of another package does not match it`() {
        val candidate = candidate(uris = listOf("androidapp://com.example.app"))

        assertThat(matcher.matches(candidate, criteria(AndroidApp("com.example")))).isFalse()
        assertThat(matcher.matches(candidate, criteria(AndroidApp("com.example.app.debug")))).isFalse()
    }

    @Test
    fun `a web uri never matches an android app`() {
        val candidate = candidate(uris = listOf("https://com.example.app", "com.example.app", "https://example.com"))

        assertThat(matcher.matches(candidate, criteria(AndroidApp("com.example.app")))).isFalse()
    }

    @Test
    fun `an android app uri never matches a web origin`() {
        val candidate = candidate(uris = listOf("androidapp://example.com"))

        assertThat(matcher.matches(candidate, criteria(WebOrigin("https://example.com")))).isFalse()
    }

    @Test
    fun `no allowed user names accept every user name`() {
        val named = candidate(uris = listOf("https://example.com"), userName = USER_NAME)
        val unnamed = candidate(uris = listOf("https://example.com"), userName = "")

        assertThat(matcher.matches(named, criteria(WebOrigin("https://example.com")))).isTrue()
        assertThat(matcher.matches(unnamed, criteria(WebOrigin("https://example.com")))).isTrue()
    }

    @Test
    fun `allowed user names accept an exact user name only`() {
        val target = WebOrigin("https://example.com")
        val allowed = setOf(USER_NAME, "grace@passbolt.com")

        listOf(USER_NAME to true, "Ada@passbolt.com" to false, "ada" to false, "" to false).forEach { (userName, isMatching) ->
            val candidate = candidate(uris = listOf("https://example.com"), userName = userName)

            assertWithMessage(userName).that(matcher.matches(candidate, criteria(target, allowed))).isEqualTo(isMatching)
        }
    }

    @Test
    fun `an allowed user name does not make another target match`() {
        val candidate = candidate(uris = listOf("https://example.com"), userName = USER_NAME)

        assertThat(matcher.matches(candidate, criteria(WebOrigin("https://other.org"), setOf(USER_NAME)))).isFalse()
        assertThat(matcher.matches(candidate, criteria(AndroidApp("com.example.app"), setOf(USER_NAME)))).isFalse()
    }

    private fun criteria(
        target: PasswordRequestTarget,
        allowedUserNames: Set<String> = emptySet(),
    ) = PasswordMatchCriteria(target, allowedUserNames)

    private fun candidate(
        uris: List<String>,
        userName: String = USER_NAME,
    ) = PasswordCandidate(
        resource = resource(),
        name = "Example",
        userName = userName,
        uris = uris,
    )

    private fun resource() =
        ResourceUiModel(
            resourceId = "resource-id",
            resourceTypeId = "resource-type-id",
            slug = V5Default.slug,
            folderId = null,
            permission = ResourcePermission.READ,
            favouriteId = null,
            modified = ZonedDateTime.now(),
            expiry = null,
            metadataKeyId = null,
            metadataKeyType = null,
            metadataJsonModel = MetadataJsonModel("{}"),
        )

    private companion object {
        private const val USER_NAME = "ada@passbolt.com"
    }
}
