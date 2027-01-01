package com.example.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NodeDao {
    @Query("SELECT * FROM nodes ORDER BY isDefault DESC, online DESC, latencyMs ASC")
    fun observeAll(): Flow<List<NodeEntity>>

    @Query("SELECT * FROM nodes")
    suspend fun getAll(): List<NodeEntity>

    @Query("SELECT * FROM nodes WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): NodeEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(nodes: List<NodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(node: NodeEntity)

    @Query("UPDATE nodes SET isDefault = CASE WHEN url = :url THEN 1 ELSE 0 END")
    suspend fun setDefaultNode(url: String)

    @Query("DELETE FROM nodes WHERE url = :url AND isCustom = 1")
    suspend fun deleteCustomNode(url: String)

    @Query("DELETE FROM nodes WHERE url IN (:urls) AND isCustom = 0")
    suspend fun deleteNonCustomByUrls(urls: List<String>)

    @Query("SELECT COUNT(*) FROM nodes")
    suspend fun count(): Int
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY isActive DESC, label ASC")
    fun observeAll(): Flow<List<WalletAccountEntity>>

    @Query("SELECT * FROM wallets WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<WalletAccountEntity?>

    @Query("SELECT * FROM wallets WHERE address = :address LIMIT 1")
    suspend fun getByAddress(address: String): WalletAccountEntity?

    @Query("SELECT * FROM wallets")
    suspend fun getAll(): List<WalletAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(wallet: WalletAccountEntity)

    @Query("UPDATE wallets SET isActive = CASE WHEN address = :address THEN 1 ELSE 0 END")
    suspend fun setActiveWallet(address: String)

    @Query("UPDATE wallets SET label = :label WHERE address = :address")
    suspend fun updateLabel(address: String, label: String)

    @Query("DELETE FROM wallets WHERE address = :address")
    suspend fun deleteByAddress(address: String)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE walletAddress = :address ORDER BY nemTimestamp DESC LIMIT 50")
    fun observeForWallet(address: String): Flow<List<TransactionEntity>>

    @Query("SELECT txHash FROM transactions WHERE walletAddress = :address")
    suspend fun getHashesForWallet(address: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TransactionEntity>)

    @Query("SELECT * FROM transactions WHERE txHash = :txHash LIMIT 1")
    suspend fun getByHash(txHash: String): TransactionEntity?

    @Query("DELETE FROM transactions WHERE txHash = :txHash")
    suspend fun deleteByHash(txHash: String)

    @Query("DELETE FROM transactions WHERE walletAddress = :address")
    suspend fun deleteForWallet(address: String)
}

@Dao
interface HarvestDao {
    @Query("SELECT * FROM harvest_records WHERE walletAddress = :address ORDER BY height DESC LIMIT 50")
    fun observeForWallet(address: String): Flow<List<HarvestRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<HarvestRecordEntity>)

    @Query("DELETE FROM harvest_records WHERE walletAddress = :address")
    suspend fun deleteForWallet(address: String)
}

@Dao
interface PayoutRuleDao {
    @Query("SELECT * FROM payout_rules ORDER BY autoSyncEnabled DESC, id DESC")
    fun observeAll(): Flow<List<PayoutRuleEntity>>

    @Query("SELECT * FROM payout_rules")
    suspend fun getAll(): List<PayoutRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: PayoutRuleEntity): Long

    @Update
    suspend fun update(rule: PayoutRuleEntity)

    @Query("DELETE FROM payout_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ServiceFeeLogDao {
    @Query("SELECT * FROM service_fee_logs ORDER BY createdAtMs DESC LIMIT 50")
    fun observeAll(): Flow<List<ServiceFeeLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ServiceFeeLogEntity): Long

    @Query("UPDATE service_fee_logs SET status = :status, txHash = :txHash WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, txHash: String)

    @Query("DELETE FROM service_fee_logs WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY name COLLATE NOCASE ASC, createdAtMs DESC")
    fun observeAll(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE address = :address LIMIT 1")
    suspend fun getByAddress(address: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(contact: ContactEntity): Long

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

