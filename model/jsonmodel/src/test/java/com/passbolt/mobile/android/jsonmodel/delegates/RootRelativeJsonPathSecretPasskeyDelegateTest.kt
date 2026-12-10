package com.passbolt.mobile.android.jsonmodel.delegates

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.passbolt.mobile.android.jsonmodel.JsonModel
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule

class RootRelativeJsonPathSecretPasskeyDelegateTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(jsonPathDelegatesTestModule)
        }

    @Test
    fun `read should work as expected`() {
        val passkey = requireNotNull(TestModel(PASSKEY_SECRET).passkey)

        assertThat(passkey.rpId).isEqualTo("example.com")
        assertThat(passkey.credentialId).isEqualTo("Y3JlZGVudGlhbC1pZC0wMQ")
        assertThat(passkey.privateKey).isEqualTo(PRIVATE_KEY)
        assertThat(passkey.userDisplayName).isEqualTo("Ada Lovelace")
    }

    @Test
    fun `read for missing, null and not object values should return null`() {
        listOf("""{}""", """{"passkey": null}""", """{"passkey": "example.com"}""", """{"passkey": 1}""", """{"passkey": []}""")
            .forEach { json ->
                assertWithMessage(json).that(TestModel(json).passkey).isNull()
            }
    }

    @Test
    fun `read for a member of the wrong type should return null`() {
        listOf("rp_id", "credential_id", "private_key", "user_display_name").forEach { member ->
            val json = """{"passkey": {"$member": {}}}"""

            assertWithMessage(member).that(TestModel(json).passkey).isNull()
        }
    }

    @Test
    fun `members missing from the object should read as null`() {
        val passkey = requireNotNull(TestModel("""{"passkey": {}}""").passkey)

        assertThat(passkey.rpId).isNull()
        assertThat(passkey.credentialId).isNull()
        assertThat(passkey.privateKey).isNull()
        assertThat(passkey.userDisplayName).isNull()
    }

    @Test
    fun `the model should not print the private key`() {
        val passkey = requireNotNull(TestModel(PASSKEY_SECRET).passkey)

        assertThat(passkey.toString()).doesNotContain(PRIVATE_KEY)
    }

    private class TestModel(
        override var json: String?,
    ) : JsonModel {
        val passkey by RootRelativeJsonPathSecretPasskeyDelegate(jsonPath = "passkey")
    }

    private companion object {
        private const val PRIVATE_KEY =
            "MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw"
        private const val PASSKEY_SECRET =
            """
            {
                "object_type": "PASSBOLT_SECRET_DATA",
                "resource_type_slug": "v5-passkey",
                "username": "ada@example.com",
                "passkey": {
                    "rp_id": "example.com",
                    "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                    "algorithm": -7,
                    "private_key": "$PRIVATE_KEY",
                    "user_display_name": "Ada Lovelace"
                }
            }
            """
    }
}
