package com.arievscalia.kerb.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

private const val ACTIVE = "SELECT * FROM trips WHERE disconnectedAt IS NULL ORDER BY connectedAt DESC, id DESC LIMIT 1"

@Dao
interface TripDao {
    // Never replace a trip: REPLACE would cascade-delete its reminders.
    @Insert
    suspend fun insert(trip: TripEntity)

    @Query("SELECT * FROM trips ORDER BY connectedAt DESC, id DESC")
    fun getAll(): Flow<List<TripEntity>>

    @Query(ACTIVE)
    suspend fun getActive(): TripEntity?

    @Query(ACTIVE)
    fun observeActive(): Flow<TripEntity?>

    @Query("""
        UPDATE trips SET disconnectedAt = MAX(connectedAt, :at),
                         durationMs = MAX(0, :at - connectedAt)
        WHERE id = :id AND disconnectedAt IS NULL
    """)
    suspend fun close(id: String, at: Long): Int

    // Repair legacy duplicates without deleting any history or associated reminders.
    @Query("""
        UPDATE trips SET disconnectedAt = :latestStart, durationMs = :latestStart - connectedAt
        WHERE disconnectedAt IS NULL AND id != :keep
    """)
    suspend fun closeOlder(keep: String, latestStart: Long)
}
