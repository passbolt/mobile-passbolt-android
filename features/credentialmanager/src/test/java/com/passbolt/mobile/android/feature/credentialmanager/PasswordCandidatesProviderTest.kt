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
import com.passbolt.mobile.android.common.urimatcher.AutofillUriMatcher
import com.passbolt.mobile.android.common.urimatcher.PublicSuffixChecker
import com.passbolt.mobile.android.commontest.urimatcher.TestPublicSuffixChecker
import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourcesUseCase
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.supportedresourceTypes.SupportedContentTypes.passwordSlugs
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.ZonedDateTime

class PasswordCandidatesProviderTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                jsonModelModule,
                module {
                    single { mock<GetLocalResourcesUseCase>() }
                    single<PublicSuffixChecker> { TestPublicSuffixChecker() }
                    singleOf(::AutofillUriMatcher)
                    singleOf(::PasswordMatcher)
                    singleOf(::PasswordSearchTextProvider)
                    singleOf(::PasswordCandidatesProvider)
                },
            )
        }

    private val getLocalResourcesUseCase: GetLocalResourcesUseCase by inject()
    private val provider: PasswordCandidatesProvider by inject()

    @Test
    fun `the password slugs and the search text of a web origin reach the local query`() =
        runTest {
            localPasswords()

            provider.passwordsMatching(PasswordMatchCriteria(WebOrigin("https://login.example.com"), emptySet()))

            verify(getLocalResourcesUseCase)
                .execute(GetLocalResourcesUseCase.Input(slugs = passwordSlugs, searchQuery = "example com"))
        }

    @Test
    fun `the password slugs and the search text of an android app reach the local query`() =
        runTest {
            localPasswords()

            provider.passwordsMatching(PasswordMatchCriteria(AndroidApp("com.example.app"), emptySet()))

            verify(getLocalResourcesUseCase)
                .execute(GetLocalResourcesUseCase.Input(slugs = passwordSlugs, searchQuery = "androidapp com example app"))
        }

    @Test
    fun `only the passwords the precise rule accepts are returned`() =
        runTest {
            val sameHost = password("same-host", uri = "https://login.example.com")
            val parentDomain = password("parent-domain", uri = "example.com")
            val otherHost = password("other-host", uri = "https://example.org")
            val subdomain = password("subdomain", uri = "https://shop.login.example.com")
            val otherScheme = password("other-scheme", uri = "http://login.example.com")
            localPasswords(sameHost, parentDomain, otherHost, subdomain, otherScheme)

            val matching = provider.passwordsMatching(PasswordMatchCriteria(WebOrigin("https://login.example.com"), emptySet()))

            assertThat(matching.map { it.resource }).containsExactly(sameHost, parentDomain)
        }

    @Test
    fun `an android app is offered the passwords that carry its exact uri`() =
        runTest {
            val app = password("app", uri = "androidapp://com.example.app")
            val otherApp = password("other-app", uri = "androidapp://com.example.app.debug")
            val website = password("website", uri = "https://app.example.com")
            localPasswords(app, otherApp, website)

            val matching = provider.passwordsMatching(PasswordMatchCriteria(AndroidApp("com.example.app"), emptySet()))

            assertThat(matching.map { it.resource }).containsExactly(app)
        }

    @Test
    fun `allowed user names narrow the result`() =
        runTest {
            val ada = password("ada", uri = "https://example.com", userName = "ada@passbolt.com")
            val grace = password("grace", uri = "https://example.com", userName = "grace@passbolt.com")
            localPasswords(ada, grace)
            val criteria = PasswordMatchCriteria(WebOrigin("https://example.com"), setOf("grace@passbolt.com"))

            assertThat(provider.passwordsMatching(criteria).map { it.resource }).containsExactly(grace)
        }

    @Test
    fun `matching passwords are ordered by their modification time, newest first`() =
        runTest {
            val oldest = password("oldest", uri = "https://example.com", modified = MODIFIED.minusDays(2))
            val newest = password("newest", uri = "https://example.com", modified = MODIFIED)
            val middle = password("middle", uri = "https://example.com", modified = MODIFIED.minusDays(1))
            localPasswords(oldest, newest, middle)

            val matching = provider.passwordsMatching(PasswordMatchCriteria(WebOrigin("https://example.com"), emptySet()))

            assertThat(matching.map { it.resource }).containsExactly(newest, middle, oldest).inOrder()
        }

    @Test
    fun `no local passwords give no candidates`() =
        runTest {
            localPasswords()

            assertThat(provider.passwordsMatching(PasswordMatchCriteria(WebOrigin("https://example.com"), emptySet()))).isEmpty()
        }

    @Test
    fun `a matching password is found by its id however many newer passwords match`() =
        runTest {
            val passwords =
                (0 until MATCHING_PASSWORDS).map { index ->
                    password("password-$index", uri = "https://example.com", modified = MODIFIED.minusDays(index.toLong()))
                }
            localPasswords(*passwords.toTypedArray())
            val criteria = PasswordMatchCriteria(WebOrigin("https://example.com"), emptySet())

            val oldest = provider.matchingPasswordById(passwords.last().resourceId, criteria)

            assertThat(oldest?.resource).isEqualTo(passwords.last())
        }

    @Test
    fun `a password that stopped matching the target is not found by its id`() =
        runTest {
            localPasswords(password("moved", uri = "https://example.org"))
            val criteria = PasswordMatchCriteria(WebOrigin("https://example.com"), emptySet())

            assertThat(provider.matchingPasswordById("moved", criteria)).isNull()
        }

    @Test
    fun `a password whose user name is not allowed is not found by its id`() =
        runTest {
            localPasswords(password("ada", uri = "https://example.com", userName = "ada@passbolt.com"))
            val criteria = PasswordMatchCriteria(WebOrigin("https://example.com"), setOf("grace@passbolt.com"))

            assertThat(provider.matchingPasswordById("ada", criteria)).isNull()
        }

    @Test
    fun `an unknown resource id finds no password`() =
        runTest {
            localPasswords(password("known", uri = "https://example.com"))
            val criteria = PasswordMatchCriteria(WebOrigin("https://example.com"), emptySet())

            assertThat(provider.matchingPasswordById("unknown", criteria)).isNull()
        }

    private suspend fun localPasswords(vararg passwords: ResourceUiModel) {
        whenever(getLocalResourcesUseCase.execute(any()))
            .thenReturn(GetLocalResourcesUseCase.Output(passwords.toList()))
    }

    private fun password(
        resourceId: String,
        uri: String,
        userName: String = "ada@passbolt.com",
        modified: ZonedDateTime = MODIFIED,
    ) = ResourceUiModel(
        resourceId = resourceId,
        resourceTypeId = "resource-type-id",
        slug = V5Default.slug,
        folderId = null,
        permission = ResourcePermission.READ,
        favouriteId = null,
        modified = modified,
        expiry = null,
        metadataKeyId = null,
        metadataKeyType = null,
        metadataJsonModel = MetadataJsonModel("""{"name":"Example","username":"$userName","uris":["$uri"]}"""),
    )

    private companion object {
        private const val MATCHING_PASSWORDS = 25
        private val MODIFIED: ZonedDateTime = ZonedDateTime.parse("2026-11-19T10:15:30Z")
    }
}
