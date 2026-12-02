package com.axelfrache.salty.core.database

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Opens a database created with the version 1 schema through [SaltyDatabase.create]:
 * Room runs the migrations, then checks the result matches the current entities exactly.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class SaltyDatabaseMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file by lazy { context.getDatabasePath("salty.db") }

    @Before
    fun createVersion1() {
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `pending_operations` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `entity_type` TEXT NOT NULL, " +
                    "`entity_id` TEXT NOT NULL, `type` TEXT NOT NULL, `payload` TEXT, " +
                    "`created_at` INTEGER NOT NULL, `attempts` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_pending_operations_entity_type_entity_id` " +
                    "ON `pending_operations` (`entity_type`, `entity_id`)",
            )
            db.execSQL(
                "INSERT INTO pending_operations (entity_type, entity_id, type, payload, created_at, attempts) " +
                    "VALUES ('journal_entry', '42', 'CREATE', '{}', 1000, 0)",
            )
            db.version = 1
        }
    }

    @After
    fun deleteDatabase() {
        context.deleteDatabase("salty.db")
    }

    @Test
    fun `migration 1 to 2 keeps pending operations and adds the catalogue cache`() = runTest {
        val database = SaltyDatabase.create(context)
        try {
            assertEquals("42", database.pendingOperationDao().getOldest(10).single().entityId)
            assertEquals(emptyList<Any>(), database.catalogueDao().observe("popular").first())
            assertEquals(2, database.openHelper.readableDatabase.version)
        } finally {
            database.close()
        }
    }
}
