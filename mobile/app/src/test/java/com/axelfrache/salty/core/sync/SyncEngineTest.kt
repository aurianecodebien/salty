package com.axelfrache.salty.core.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.axelfrache.salty.core.database.SaltyDatabase
import com.axelfrache.salty.core.database.dao.PendingOperationDao
import com.axelfrache.salty.core.database.entity.OperationType
import com.axelfrache.salty.core.database.entity.PendingOperationEntity
import java.io.IOException
import java.time.Instant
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
class SyncEngineTest {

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
    fun syncPending_pushesEverythingInOrderAcrossBatches() = runTest {
        (1..5).forEach { enqueue("e$it", createdAt = it.toLong()) }
        val handler = FakeHandler { SyncResult.Success }

        val outcome = SyncEngine(dao, listOf(handler), batchSize = 2).syncPending()

        assertEquals(SyncOutcome.Done, outcome)
        assertEquals(listOf("e1", "e2", "e3", "e4", "e5"), handler.pushed)
        assertEquals(emptyList<PendingOperationEntity>(), dao.getOldest(10))
    }

    @Test
    fun syncPending_stopsAtFirstRetryAndKeepsTheRestQueued() = runTest {
        enqueue("ok", createdAt = 1)
        enqueue("offline", createdAt = 2)
        enqueue("later", createdAt = 3)
        val handler = FakeHandler { if (it.entityId == "offline") SyncResult.Retry else SyncResult.Success }

        val outcome = SyncEngine(dao, listOf(handler)).syncPending()

        assertEquals(SyncOutcome.Retry, outcome)
        assertEquals(listOf("ok", "offline"), handler.pushed)
        val remaining = dao.getOldest(10)
        assertEquals(listOf("offline", "later"), remaining.map { it.entityId })
        assertEquals(1, remaining.first().attempts)
    }

    @Test
    fun syncPending_treatsAnExceptionAsRetry() = runTest {
        enqueue("a")
        val handler = FakeHandler { throw IOException("no network") }

        val outcome = SyncEngine(dao, listOf(handler)).syncPending()

        assertEquals(SyncOutcome.Retry, outcome)
        assertEquals(1, dao.getOldest(10).single().attempts)
    }

    @Test
    fun syncPending_dropsRejectedOperationsAndContinues() = runTest {
        enqueue("invalid", createdAt = 1)
        enqueue("valid", createdAt = 2)
        val handler = FakeHandler {
            if (it.entityId == "invalid") SyncResult.Rejected("400") else SyncResult.Success
        }

        val outcome = SyncEngine(dao, listOf(handler)).syncPending()

        assertEquals(SyncOutcome.Done, outcome)
        assertEquals(listOf("invalid", "valid"), handler.pushed)
        assertEquals(emptyList<PendingOperationEntity>(), dao.getOldest(10))
    }

    @Test(expected = IllegalArgumentException::class)
    fun constructor_rejectsDuplicateHandlers() {
        SyncEngine(dao, listOf(FakeHandler { SyncResult.Success }, FakeHandler { SyncResult.Success }))
    }

    private suspend fun enqueue(entityId: String, createdAt: Long = 0) {
        dao.insert(
            PendingOperationEntity(
                entityType = ENTITY_TYPE,
                entityId = entityId,
                type = OperationType.CREATE,
                payload = "{}",
                createdAt = Instant.ofEpochMilli(createdAt),
            ),
        )
    }

    private class FakeHandler(
        private val result: (PendingOperationEntity) -> SyncResult,
    ) : SyncHandler {
        override val entityType = ENTITY_TYPE
        val pushed = mutableListOf<String>()

        override suspend fun push(operation: PendingOperationEntity): SyncResult {
            pushed += operation.entityId
            return result(operation)
        }
    }

    private companion object {
        const val ENTITY_TYPE = "journal_entry"
    }
}
