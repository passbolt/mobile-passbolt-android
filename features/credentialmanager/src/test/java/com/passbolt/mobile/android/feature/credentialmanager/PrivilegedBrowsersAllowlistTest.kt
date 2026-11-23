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
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.passbolt.mobile.android.core.webauthn.sha256
import org.junit.Test
import java.io.File

class PrivilegedBrowsersAllowlistTest {
    private val allowlistFile = File(ALLOWLIST_PATH)
    private val apps: List<JsonObject> =
        JsonParser
            .parseString(allowlistFile.readText())
            .asJsonObject
            .getAsJsonArray("apps")
            .map { it.asJsonObject }

    @Test
    fun `every entry is an android app with a package name and at least one signature`() {
        assertThat(apps).isNotEmpty()
        apps.forEach { app ->
            assertThat(app.get("type").asString).isEqualTo("android")
            val info = app.getAsJsonObject("info")
            assertThat(info.get("package_name").asString).isNotEmpty()
            assertThat(info.getAsJsonArray("signatures")).isNotEmpty()
        }
    }

    @Test
    fun `every signature is a colon separated upper case sha256 fingerprint of a known build`() {
        apps
            .flatMap { it.getAsJsonObject("info").getAsJsonArray("signatures") }
            .map { it.asJsonObject }
            .forEach { signature ->
                assertThat(signature.get("build").asString).isIn(listOf("release", "userdebug"))
                assertThat(signature.get("cert_fingerprint_sha256").asString).matches(FINGERPRINT_PATTERN)
            }
    }

    @Test
    fun `chrome stable is listed`() {
        assertThat(packageNames()).contains("com.android.chrome")
    }

    @Test
    fun `every package is listed once because the platform parser keeps the first entry only`() {
        assertThat(packageNames()).containsNoDuplicates()
    }

    @Test
    fun `the provenance file names the published list and the digest of the bundled bytes`() {
        val provenance = JsonParser.parseString(File(PROVENANCE_PATH).readText()).asJsonObject

        assertThat(provenance.get("source").asString).isEqualTo(SOURCE_URL)
        assertThat(provenance.get("retrieved").asString).matches(DATE_PATTERN)
        assertThat(provenance.get("sha256").asString).isEqualTo(hex(allowlistFile.readBytes().sha256()))
    }

    private fun packageNames(): List<String> = apps.map { it.getAsJsonObject("info").get("package_name").asString }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private companion object {
        private const val ALLOWLIST_PATH = "src/main/res/raw/privileged_browsers.json"
        private const val PROVENANCE_PATH = "privileged_browsers.source.json"
        private const val SOURCE_URL = "https://www.gstatic.com/gpm-passkeys-privileged-apps/apps.json"
        private const val FINGERPRINT_PATTERN = "^([0-9A-F]{2}:){31}[0-9A-F]{2}$"
        private const val DATE_PATTERN = "^\\d{4}-\\d{2}-\\d{2}$"
    }
}
