package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [CredentialEntity::class],
  version = 3,
  exportSchema = false,
)
abstract class VaultDatabase : RoomDatabase() {
  abstract fun credentialDao(): CredentialDao

  companion object {
    @Volatile private var instance: VaultDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE credentials ADD COLUMN iconSource TEXT NOT NULL DEFAULT 'BUILTIN'"
          )
          db.execSQL(
            "ALTER TABLE credentials ADD COLUMN customIconPath TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE credentials ADD COLUMN iconLabel TEXT NOT NULL DEFAULT ''"
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE credentials ADD COLUMN encryptedPayload TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE credentials ADD COLUMN payloadIv TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE credentials ADD COLUMN isEncrypted INTEGER NOT NULL DEFAULT 0"
          )
        }
      }

    fun getInstance(context: Context): VaultDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                VaultDatabase::class.java,
                "vault_database",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
              .fallbackToDestructiveMigration(false)
              .build()
              .also { instance = it }
        }
    }
  }
}
