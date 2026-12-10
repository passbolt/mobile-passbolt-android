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

package com.passbolt.mobile.android.assetlinks

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.MATCHED
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.MISMATCH
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.NO_STATEMENT
import org.junit.Test

class AssetLinksStatementsTest {
    @Test
    fun `matches a statement granting login credentials to the package and certificate`() {
        val verdict = AssetLinksStatements.verdict(statementList(statement()), PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MATCHED)
    }

    @Test
    fun `matches when the caller's statement is not the first of several`() {
        val statementList =
            statementList(
                WEB_STATEMENT,
                statement(packageName = "com.example.other"),
                "42",
                statement(),
            )

        val verdict = AssetLinksStatements.verdict(statementList, PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MATCHED)
    }

    @Test
    fun `matches a relation list naming login credentials among other relations`() {
        val statementList = statementList(statement(relations = listOf(HANDLE_ALL_URLS, LOGIN_CREDENTIALS)))

        val verdict = AssetLinksStatements.verdict(statementList, PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MATCHED)
    }

    @Test
    fun `matches when the target lists more certificates than the caller has`() {
        val statementList = statementList(statement(fingerprints = listOf(OTHER_FINGERPRINT, FINGERPRINT)))

        val verdict = AssetLinksStatements.verdict(statementList, PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MATCHED)
    }

    @Test
    fun `compares fingerprints without separators and case`() {
        val lowerCaseWithoutColons = FINGERPRINT.replace(":", "").lowercase()

        val verdict = AssetLinksStatements.verdict(statementList(statement()), PACKAGE_NAME, listOf(lowerCaseWithoutColons))

        assertThat(verdict).isEqualTo(MATCHED)
    }

    @Test
    fun `requires every signing certificate of the caller to be listed`() {
        val verdict =
            AssetLinksStatements.verdict(statementList(statement()), PACKAGE_NAME, listOf(FINGERPRINT, OTHER_FINGERPRINT))

        assertThat(verdict).isEqualTo(MISMATCH)
    }

    @Test
    fun `requires at least one caller certificate`() {
        val verdict = AssetLinksStatements.verdict(statementList(statement()), PACKAGE_NAME, emptyList())

        assertThat(verdict).isEqualTo(MISMATCH)
    }

    @Test
    fun `rejects a statement with another relation`() {
        val statementList = statementList(statement(relations = listOf(HANDLE_ALL_URLS)))

        val verdict = AssetLinksStatements.verdict(statementList, PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MISMATCH)
    }

    @Test
    fun `rejects a statement for another package`() {
        val verdict = AssetLinksStatements.verdict(statementList(statement()), "com.example.other", listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MISMATCH)
    }

    @Test
    fun `rejects a statement for another namespace`() {
        val statementList = statementList(statement(namespace = "web"))

        val verdict = AssetLinksStatements.verdict(statementList, PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MISMATCH)
    }

    @Test
    fun `rejects a statement for another certificate`() {
        val verdict = AssetLinksStatements.verdict(statementList(statement()), PACKAGE_NAME, listOf(OTHER_FINGERPRINT))

        assertThat(verdict).isEqualTo(MISMATCH)
    }

    @Test
    fun `ignores include entries`() {
        val verdict = AssetLinksStatements.verdict(statementList(INCLUDE_ENTRY), PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MISMATCH)
    }

    @Test
    fun `ignores include entries next to a matching statement`() {
        val statementList = statementList(INCLUDE_ENTRY, statement())

        val verdict = AssetLinksStatements.verdict(statementList, PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MATCHED)
    }

    @Test
    fun `an empty statement list is a mismatch`() {
        val verdict = AssetLinksStatements.verdict("[]", PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(MISMATCH)
    }

    @Test
    fun `treats an invalid statement list as no statement`() {
        listOf("<html></html>", "{}", "", "not json at all", "[{").forEach { statementList ->
            val verdict = AssetLinksStatements.verdict(statementList, PACKAGE_NAME, listOf(FINGERPRINT))

            assertThat(verdict).isEqualTo(NO_STATEMENT)
        }
    }

    @Test
    fun `treats a deeply nested statement list as no statement`() {
        val verdict = AssetLinksStatements.verdict("[".repeat(NESTING_DEPTH), PACKAGE_NAME, listOf(FINGERPRINT))

        assertThat(verdict).isEqualTo(NO_STATEMENT)
    }

    private fun statementList(vararg statements: String) = statements.joinToString(prefix = "[", postfix = "]")

    private fun statement(
        relations: List<String> = listOf(LOGIN_CREDENTIALS),
        namespace: String = "android_app",
        packageName: String = PACKAGE_NAME,
        fingerprints: List<String> = listOf(FINGERPRINT),
    ) = """
        {
          "relation": ${jsonStrings(relations)},
          "target": {
            "namespace": "$namespace",
            "package_name": "$packageName",
            "sha256_cert_fingerprints": ${jsonStrings(fingerprints)}
          }
        }
        """.trimIndent()

    private fun jsonStrings(values: List<String>) = values.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }

    private companion object {
        private const val PACKAGE_NAME = "com.example.app"
        private const val LOGIN_CREDENTIALS = "delegate_permission/common.get_login_creds"
        private const val HANDLE_ALL_URLS = "delegate_permission/common.handle_all_urls"
        private const val INCLUDE_ENTRY = """{"include": "https://example.com/other-statements.json"}"""
        private const val WEB_STATEMENT =
            """{"relation": ["$LOGIN_CREDENTIALS"], "target": {"namespace": "web", "site": "https://www.example.com"}}"""
        private const val NESTING_DEPTH = 100_000
        private const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        private const val OTHER_FINGERPRINT =
            "00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF"
    }
}
