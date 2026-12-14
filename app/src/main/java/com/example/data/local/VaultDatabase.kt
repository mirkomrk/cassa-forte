package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    CredentialEntity::class,
    WalletCardEntity::class,
    VaultDocumentEntity::class,
    PrivateBackupServerEntity::class,
  ],
  version = 6,
  exportSchema = false,
)
abstract class VaultDatabase : RoomDatabase() {
  abstract fun credentialDao(): CredentialDao
  abstract fun walletCardDao(): WalletCardDao
  abstract fun vaultDocumentDao(): VaultDocumentDao
  abstract fun privateBackupServerDao(): PrivateBackupServerDao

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

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `wallet_cards` (
              `id` TEXT NOT NULL,
              `encryptedPayload` TEXT NOT NULL DEFAULT '',
              `payloadIv` TEXT NOT NULL DEFAULT '',
              `isEncrypted` INTEGER NOT NULL DEFAULT 1,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
        }
      }

    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vault_documents` (
              `id` TEXT NOT NULL,
              `encryptedPayload` TEXT NOT NULL DEFAULT '',
              `payloadIv` TEXT NOT NULL DEFAULT '',
              `isEncrypted` INTEGER NOT NULL DEFAULT 1,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
        }
      }

    val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `private_backup_servers` (
              `id` TEXT NOT NULL,
              `encryptedPayload` TEXT NOT NULL DEFAULT '',
              `payloadIv` TEXT NOT NULL DEFAULT '',
              `isEncrypted` INTEGER NOT NULL DEFAULT 1,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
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
              .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
              )
              .fallbackToDestructiveMigration(false)
              .build()
              .also { instance = it }
        }
    }
  }
}
