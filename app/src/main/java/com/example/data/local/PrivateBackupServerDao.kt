package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PrivateBackupServerDao {
  @Query("SELECT * FROM private_backup_servers")
  fun observeAllRaw(): Flow<List<PrivateBackupServerEntity>>

  @Query("SELECT * FROM private_backup_servers")
  suspend fun getAllRaw(): List<PrivateBackupServerEntity>

  @Query("SELECT * FROM private_backup_servers WHERE id = :id LIMIT 1")
  fun observeByIdRaw(id: String): Flow<PrivateBackupServerEntity?>

  @Query("SELECT * FROM private_backup_servers WHERE id = :id LIMIT 1")
  suspend fun getByIdRaw(id: String): PrivateBackupServerEntity?

  @Query("SELECT COUNT(*) FROM private_backup_servers")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: PrivateBackupServerEntity)

  @Query("DELETE FROM private_backup_servers WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM private_backup_servers")
  suspend fun deleteAll()
}
