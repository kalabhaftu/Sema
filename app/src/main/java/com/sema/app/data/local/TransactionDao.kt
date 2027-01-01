package com.sema.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: TransactionEntity): Long

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC LIMIT 1")
    fun observeLatest(): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE dedupKey = :dedupKey LIMIT 1")
    suspend fun getByDedupKey(dedupKey: String): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC LIMIT 1")
    suspend fun getLatest(): TransactionEntity?

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
