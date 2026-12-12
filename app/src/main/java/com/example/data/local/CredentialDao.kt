package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CredentialDao {
  @Query("SELECT * FROM credentials")
  fun observeAllRaw(): Flow<List<CredentialEntity>>

  @Query("SELECT * FROM credentials")
  suspend fun getAllRaw(): List<CredentialEntity>

  @Query("SELECT * FROM credentials WHERE id = :id LIMIT 1")
  fun observeByIdRaw(id: String): Flow<CredentialEntity?>

  @Query("SELECT * FROM credentials WHERE id = :id LIMIT 1")
  suspend fun getByIdRaw(id: String): CredentialEntity?

  @Query("SELECT COUNT(*) FROM credentials")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: CredentialEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<CredentialEntity>)

  @Query("DELETE FROM credentials WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM credentials")
  suspend fun deleteAll()

  @Transaction
  suspend fun replaceAllTransaction(entities: List<CredentialEntity>) {
    deleteAll()
    if (entities.isNotEmpty()) {
      upsertAll(entities)
    }
  }
}
