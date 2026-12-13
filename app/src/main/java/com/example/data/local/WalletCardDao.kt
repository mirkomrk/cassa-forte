package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletCardDao {
  @Query("SELECT * FROM wallet_cards")
  fun observeAllRaw(): Flow<List<WalletCardEntity>>

  @Query("SELECT * FROM wallet_cards")
  suspend fun getAllRaw(): List<WalletCardEntity>

  @Query("SELECT * FROM wallet_cards WHERE id = :id LIMIT 1")
  fun observeByIdRaw(id: String): Flow<WalletCardEntity?>

  @Query("SELECT * FROM wallet_cards WHERE id = :id LIMIT 1")
  suspend fun getByIdRaw(id: String): WalletCardEntity?

  @Query("SELECT COUNT(*) FROM wallet_cards")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: WalletCardEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<WalletCardEntity>)

  @Query("DELETE FROM wallet_cards WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM wallet_cards")
  suspend fun deleteAll()

  @Transaction
  suspend fun replaceAllTransaction(entities: List<WalletCardEntity>) {
    deleteAll()
    if (entities.isNotEmpty()) {
      upsertAll(entities)
    }
  }
}
