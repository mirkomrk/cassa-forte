package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDocumentDao {
  @Query("SELECT * FROM vault_documents")
  fun observeAllRaw(): Flow<List<VaultDocumentEntity>>

  @Query("SELECT * FROM vault_documents")
  suspend fun getAllRaw(): List<VaultDocumentEntity>

  @Query("SELECT * FROM vault_documents WHERE id = :id LIMIT 1")
  fun observeByIdRaw(id: String): Flow<VaultDocumentEntity?>

  @Query("SELECT * FROM vault_documents WHERE id = :id LIMIT 1")
  suspend fun getByIdRaw(id: String): VaultDocumentEntity?

  @Query("SELECT COUNT(*) FROM vault_documents")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: VaultDocumentEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<VaultDocumentEntity>)

  @Query("DELETE FROM vault_documents WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM vault_documents")
  suspend fun deleteAll()

  @Transaction
  suspend fun replaceAllTransaction(entities: List<VaultDocumentEntity>) {
    deleteAll()
    if (entities.isNotEmpty()) {
      upsertAll(entities)
    }
  }
}
