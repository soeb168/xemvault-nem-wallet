package com.example.core.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "nodes")
data class NodeEntity(
    @PrimaryKey val url: String,
    val name: String,
    val region: String,
    val network: String, // "MAINNET" or "TESTNET"
    val isCustom: Boolean = false,
    val isDefault: Boolean = false,
    val isTls: Boolean = true,
    val online: Boolean = false,
    val latencyMs: Long = 0L,
    val blockHeight: Long = 0L,
    val nodeVersion: String = "NIS1",
    val lastCheckedMs: Long = 0L,
    val statusMessage: String = "Belum dipindai",
)

@Entity(tableName = "wallets")
data class WalletAccountEntity(
    @PrimaryKey val address: String,
    val label: String,
    val network: String,
    val hasEncryptedKey: Boolean = false,
    val encryptedPrivateKey: String? = null,
    val publicKey: String? = null,
    val balanceMicro: Long = 0L,
    val vestedBalanceMicro: Long = 0L,
    val importance: Double = 0.0,
    val harvestedBlocks: Long = 0L,
    val remoteHarvestStatus: String = "INACTIVE",
    val lastSyncedMs: Long = 0L,
    val isActive: Boolean = false,
    val pqProtected: Boolean = false,
    val hasMnemonicBackup: Boolean = false,
    val pqFingerprint: String = "",
    val derivationIndex: Int = 0,
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val txHash: String,
    val walletAddress: String,
    val direction: String, // "IN", "OUT", "SELF"
    val counterparty: String,
    val amountMicro: Long,
    val feeMicro: Long,
    val message: String,
    val blockHeight: Long,
    val nemTimestamp: Long,
    val senderAddress: String = "",
    val recipientAddress: String = "",
    val signerPublicKey: String = "",
    val txType: Int = 257,
    val deadline: Long = 0L,
    val txStatus: String = "CONFIRMED", // "BROADCASTING", "PENDING", "CONFIRMED", "FAILED"
)

@Entity(tableName = "harvest_records")
data class HarvestRecordEntity(
    @PrimaryKey val harvestId: Long,
    val walletAddress: String,
    val height: Long,
    val totalFeeMicro: Long,
    val nemTimestamp: Long,
    val blockHash: String,
    val syncedFromNodeUrl: String,
)

@Entity(tableName = "payout_rules")
data class PayoutRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val nodeUrl: String,
    val nodeName: String,
    val payoutAddress: String,
    val minThresholdMicro: Long = 5_000_000L, // default 5 XEM
    val syncIntervalMinutes: Int = 15,
    val payoutEndpointUrl: String = "",
    val autoSyncEnabled: Boolean = true,
    val lastPingCode: Int = 0,
    val lastPingLatencyMs: Long = 0L,
    val lastCheckedMs: Long = 0L,
    val statusLabel: String = "Siap dipindai",
    val trackedRewardMicro: Long = 0L,
)

@Entity(tableName = "service_fee_logs")
data class ServiceFeeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recipientAddress: String,
    val feeCollectorAddress: String,
    val txAmountMicro: Long,
    val serviceFeeMicro: Long,
    val nisNetworkFeeMicro: Long,
    val network: String,
    val status: String, // "DRAFT", "BROADCASTED", "RECEIVED"
    val txHash: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val address: String,
    val network: String, // "MAINNET" or "TESTNET"
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

