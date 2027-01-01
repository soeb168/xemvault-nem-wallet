package com.example.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NodeEntity::class,
        WalletAccountEntity::class,
        TransactionEntity::class,
        HarvestRecordEntity::class,
        PayoutRuleEntity::class,
        ServiceFeeLogEntity::class,
        ContactEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class XemVaultDatabase : RoomDatabase() {
    abstract fun nodeDao(): NodeDao
    abstract fun walletDao(): WalletDao
    abstract fun transactionDao(): TransactionDao
    abstract fun harvestDao(): HarvestDao
    abstract fun payoutRuleDao(): PayoutRuleDao
    abstract fun serviceFeeLogDao(): ServiceFeeLogDao
    abstract fun contactDao(): ContactDao

    companion object {
        @Volatile
        private var INSTANCE: XemVaultDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `service_fee_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `recipientAddress` TEXT NOT NULL,
                        `feeCollectorAddress` TEXT NOT NULL,
                        `txAmountMicro` INTEGER NOT NULL,
                        `serviceFeeMicro` INTEGER NOT NULL,
                        `nisNetworkFeeMicro` INTEGER NOT NULL,
                        `network` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `txHash` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `wallets` ADD COLUMN `pqProtected` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `wallets` ADD COLUMN `hasMnemonicBackup` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `wallets` ADD COLUMN `pqFingerprint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `wallets` ADD COLUMN `derivationIndex` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `senderAddress` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `recipientAddress` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `signerPublicKey` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `txType` INTEGER NOT NULL DEFAULT 257")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `deadline` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `contacts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `network` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `txStatus` TEXT NOT NULL DEFAULT 'CONFIRMED'")
            }
        }

        fun getInstance(context: Context): XemVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    XemVaultDatabase::class.java,
                    "xemvault.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

