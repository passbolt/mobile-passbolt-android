package com.passbolt.mobile.android.jsonmodel.delegates

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.passbolt.mobile.android.jsonmodel.JsonModel
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule

class RootRelativeJsonPathNullableBooleanDelegateTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(jsonPathDelegatesTestModule)
        }

    @Test
    fun `read should work as expected`() {
        assertThat(TestModel("""{"testBooleanField": true}""").testBooleanField).isTrue()
        assertThat(TestModel("""{"testBooleanField": false}""").testBooleanField).isFalse()
    }

    @Test
    fun `read for null, missing and not boolean values should return null`() {
        listOf(
            """{"testBooleanField": null}""",
            """{}""",
            """{"testBooleanField": "true"}""",
            """{"testBooleanField": 1}""",
            """{"testBooleanField": {"nested": true}}""",
        ).forEach { json ->
            assertThat(TestModel(json).testBooleanField).isNull()
        }
    }

    @Test
    fun `field write should work as expected`() {
        val jsonModel = TestModel("""{"testBooleanField": false}""")

        jsonModel.testBooleanField = true

        val jsonObject = Gson().fromJson(jsonModel.json, JsonObject::class.java)
        assertThat(jsonObject["testBooleanField"].asJsonPrimitive.isBoolean).isTrue()
        assertThat(jsonObject["testBooleanField"].asBoolean).isTrue()
    }

    @Test
    fun `field null write should work as expected`() {
        val jsonModel = TestModel("""{"testBooleanField": true}""")

        jsonModel.testBooleanField = null

        val jsonObject = Gson().fromJson(jsonModel.json, JsonObject::class.java)
        assertThat(jsonObject["testBooleanField"]).isNull()
    }

    @Test
    fun `field write should create new one if not existing`() {
        val jsonModel = TestModel("""{}""")

        jsonModel.testBooleanField = true

        val jsonObject = Gson().fromJson(jsonModel.json, JsonObject::class.java)
        assertThat(jsonObject["testBooleanField"].asBoolean).isTrue()
    }

    private class TestModel(
        override var json: String?,
    ) : JsonModel {
        var testBooleanField by RootRelativeJsonPathNullableBooleanDelegate(jsonPath = "testBooleanField")
    }
}
