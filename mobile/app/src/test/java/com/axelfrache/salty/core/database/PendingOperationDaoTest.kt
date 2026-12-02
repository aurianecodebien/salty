package com.axelfrache.salty.core.database

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.axelfrache.salty.core.database.dao.PendingOperationDao
import com.axelfrache.salty.core.database.entity.OperationType
import com.axelfrache.salty.core.database.entity.PendingOperationEntity
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PendingOperationDaoTest {

    private lateinit var database: SaltyDatabase
    private lateinit var dao: PendingOperationDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SaltyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.pendingOperationDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun getOldest_returnsOperationsInCreationOrder() = runTest {
        dao.insert(operation("b", createdAt = Instant.ofEpochMilli(2_000)))
        dao.insert(operation("a", createdAt = Instant.ofEpochMilli(1_000)))
        dao.insert(operation("c", createdAt = Instant.ofEpochMilli(3_000)))

        val ids = dao.getOldest(limit = 2).map { it.entityId }

        assertEquals(listOf("a", "b"), ids)
    }

    @Test
    fun incrementAttemptsAndDelete_updateTheQueue() = runTest {
        val id = dao.insert(operation("a"))

        dao.incrementAttempts(id)
        assertEquals(1, dao.getOldest(limit = 1).single().attempts)

        dao.delete(id)
        assertEquals(0, dao.observeCount().first())
    }

    private fun operation(entityId: String, createdAt: Instant = Instant.EPOCH) =
        PendingOperationEntity(
            entityType = "journal_entry",
            entityId = entityId,
            type = OperationType.CREATE,
            payload = "{}",
            createdAt = createdAt,
        )
}
