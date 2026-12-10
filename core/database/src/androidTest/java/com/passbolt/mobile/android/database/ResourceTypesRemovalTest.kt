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

package com.passbolt.mobile.android.database

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.database.helpers.countRows
import com.passbolt.mobile.android.database.helpers.testSqlCipherDriver
import com.passbolt.mobile.android.entity.resource.Permission
import com.passbolt.mobile.android.entity.resource.Resource
import com.passbolt.mobile.android.entity.resource.ResourceType
import com.passbolt.mobile.android.entity.resource.ResourceUpdateState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.ZonedDateTime

class ResourceTypesRemovalTest {
    private lateinit var db: ResourceDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(
                    context,
                    ResourceDatabase::class.java,
                ).setDriver(testSqlCipherDriver())
                .build()
        runBlocking {
            db.resourceTypesDao().insertAll(listOf(PASSWORD_TYPE, PASSKEY_TYPE))
            db.resourcesDao().insertAll(listOf(resource("password", PASSWORD_TYPE), resource("passkey", PASSKEY_TYPE)))
        }
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun typeMissingFromTheListIsRemovedTogetherWithItsResources() =
        runBlocking {
            db.resourceTypesDao().deleteAllExcept(listOf(PASSWORD_TYPE.resourceTypeId))

            assertThat(db.resourceTypesDao().getAll()).containsExactly(PASSWORD_TYPE)
            assertThat(resourcesOf(PASSWORD_TYPE)).isEqualTo(1)
            assertThat(resourcesOf(PASSKEY_TYPE)).isEqualTo(0)
        }

    @Test
    fun listedTypesAndTheirResourcesAreKept() =
        runBlocking {
            db.resourceTypesDao().deleteAllExcept(listOf(PASSWORD_TYPE.resourceTypeId, PASSKEY_TYPE.resourceTypeId))

            assertThat(db.resourceTypesDao().getAll()).containsExactly(PASSWORD_TYPE, PASSKEY_TYPE)
            assertThat(resourcesOf(PASSWORD_TYPE)).isEqualTo(1)
            assertThat(resourcesOf(PASSKEY_TYPE)).isEqualTo(1)
        }

    private suspend fun resourcesOf(type: ResourceType): Int =
        db.countRows("SELECT resourceId FROM Resource WHERE resourceTypeId = ?", arrayOf(type.resourceTypeId))

    private companion object {
        private val PASSWORD_TYPE =
            ResourceType(resourceTypeId = "1", name = "v5-default", slug = "v5-default", deleted = null)
        private val PASSKEY_TYPE =
            ResourceType(resourceTypeId = "2", name = "v5-passkey", slug = "v5-passkey", deleted = null)

        private fun resource(
            resourceId: String,
            type: ResourceType,
        ) = Resource(
            resourceId = resourceId,
            folderId = null,
            resourcePermission = Permission.READ,
            resourceTypeId = type.resourceTypeId,
            favouriteId = null,
            modified = ZonedDateTime.now(),
            expiry = null,
            metadataKeyId = null,
            metadataKeyType = null,
            updateState = ResourceUpdateState.UPDATED,
        )
    }
}
