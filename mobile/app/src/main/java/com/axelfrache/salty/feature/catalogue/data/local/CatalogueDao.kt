package com.axelfrache.salty.feature.catalogue.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CatalogueDao {

    @Query("SELECT * FROM catalogue_movies WHERE list = :list ORDER BY position")
    abstract fun observe(list: String): Flow<List<CachedMovieEntity>>

    /** Swaps the whole list at once, so observers never see it half updated. */
    @Transaction
    open suspend fun replaceList(list: String, movies: List<CachedMovieEntity>) {
        deleteList(list)
        insertAll(movies)
    }

    @Query("DELETE FROM catalogue_movies WHERE list = :list")
    abstract suspend fun deleteList(list: String)

    // REPLACE: the API may occasionally return the same movie twice in one page.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(movies: List<CachedMovieEntity>)
}
