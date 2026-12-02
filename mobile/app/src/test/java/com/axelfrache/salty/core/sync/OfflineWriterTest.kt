package com.axelfrache.salty.core.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.axelfrache.salty.core.database.SaltyDatabase
import com.axelfrache.salty.core.database.entity.OperationType
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class OfflineWriterTest {

    private lateinit var database: SaltyDatabase
    private lateinit var writer: OfflineWriter
    private var syncRequests = 0

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SaltyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        writer = OfflineWriter(
            database = database,
            syncRequester = { syncRequests++ },
            clock = Clock.fixed(NOW, ZoneOffset.UTC),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun write_runsLocalWriteEnqueuesOperationAndRequestsSync() = runTest {
        var localWrites = 0

        writer.write("journal_entry", "42", OperationType.UPDATE, """{"id":"42"}""") {
            localWrites++
        }

        assertEquals(1, localWrites)
        val operation = database.pendingOperationDao().getOldest(10).single()
        assertEquals("journal_entry", operation.entityType)
        assertEquals("42", operation.entityId)
        assertEquals(OperationType.UPDATE, operation.type)
        assertEquals("""{"id":"42"}""", operation.payload)
        assertEquals(NOW, operation.createdAt)
        assertEquals(1, syncRequests)
    }

    @Test
    fun write_enqueuesNothingWhenLocalWriteFails() = runTest {
        try {
            writer.write("journal_entry", "42", OperationType.CREATE, "{}") {
                throw IllegalStateException("disk full")
            }
            fail("Expected the local write failure to propagate")
        } catch (expected: IllegalStateException) {
        }

        assertEquals(0, database.pendingOperationDao().getOldest(10).size)
        assertEquals(0, syncRequests)
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-02T10:00:00Z")
    }
}
