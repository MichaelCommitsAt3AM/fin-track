package com.fintrack.app.core.data.repository

import android.util.Log
import com.fintrack.app.core.data.local.FinanceDatabase
import com.fintrack.app.core.data.local.dao.TransactionDao
import com.fintrack.app.core.data.local.model.TransactionEntity
import com.fintrack.app.core.data.mapper.toDomain
import com.fintrack.app.core.data.mapper.toEntity
import com.fintrack.app.core.domain.model.RecurringTransaction
import com.fintrack.app.core.domain.model.Transaction
import com.fintrack.app.core.domain.repository.NetworkRepository
import com.fintrack.app.core.domain.repository.TransactionRepository
import com.fintrack.app.core.data.local.dao.RecurringTransactionDao
import com.fintrack.app.core.data.local.model.RecurringTransactionEntity
import com.fintrack.app.core.data.local.SyncTimestampManager
import com.fintrack.app.core.data.sync.TransactionSyncMerge
import com.google.firebase.firestore.SetOptions
import com.fintrack.app.core.profile.ProfileManager
import com.fintrack.app.core.profile.SyncGate
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class TransactionRepositoryImpl @Inject constructor(
    private val db: FinanceDatabase,
    private val profileManager: ProfileManager,
    private val syncGate: SyncGate,
    private val firestore: FirebaseFirestore,
    private val networkRepository: NetworkRepository,
    private val syncTimestampManager: SyncTimestampManager,
    private val encryptionManager: com.fintrack.app.core.security.EncryptionManager
) : TransactionRepository {

    private val transactionDao: TransactionDao = db.transactionDao()
    private val recurringTransactionDao: RecurringTransactionDao = db.recurringTransactionDao()

    /** Owner of the Room rows. Not the cloud account: see [cloudUid]. */
    private fun getUserId(): String? = profileManager.profileId()

    /** Firestore account to sync to, or null when sync must not happen (local-only, sync off). */
    private fun cloudUid(): String? = syncGate.cloudUidOrNull()

    private fun cloudUserDoc() = firestore.collection("users")
        .document(cloudUid() ?: throw IllegalStateException("Cloud sync is not enabled"))

    private fun getUserTransactionsCollection() = cloudUserDoc().collection("transactions")

    private fun getUserRecurringTransactionsCollection() = cloudUserDoc().collection("recurring_transactions")

    // ============ REGULAR TRANSACTIONS ============

    override suspend fun insertTransaction(transaction: Transaction) {
        val userId = getUserId() ?: throw IllegalStateException("User is not logged in")
        val currentTime = System.currentTimeMillis()

        // If ID is empty, generate a new one
        val transactionId = if (transaction.id.isEmpty()) {
            firestore.collection("users").document().id // local random ID, no network or path used
        } else {
            transaction.id
        }

        // Auto-mark as planned if date is in the future
        val isPlanned = transaction.date > currentTime

        val transactionWithId = transaction.copy(
            id = transactionId,
            userId = userId,
            isPlanned = isPlanned,
            updatedAt = currentTime // Set updatedAt for sync tracking
        )

        // OFFLINE-FIRST: 1. Always save locally first with isSynced = false
        transactionDao.insertTransaction(transactionWithId.toEntity())
        Log.d("TransactionRepo", "Transaction saved locally: $transactionId ${if (isPlanned) "(Planned)" else ""}")

        // 2. If sync is allowed and we're online, attempt to sync to Firestore immediately
        if (cloudUid() == null) return
        if (networkRepository.isNetworkAvailable()) {
            try {
                val encryptedData = toEncryptedMap(transactionWithId)
                getUserTransactionsCollection()
                    .document(transactionId)
                    .set(encryptedData)
                    .await()
                transactionDao.markAsSynced(transactionId)
                Log.d("TransactionRepo", "Transaction synced to Firestore: $transactionId")
            } catch (e: Exception) {
                Log.e("TransactionRepo", "Error syncing to Firestore (will retry later): ${e.message}")
            }
        } else {
            Log.d("TransactionRepo", "Offline - transaction will sync when online")
        }
    }

    override suspend fun updateTransaction(transaction: Transaction) {
        // External (M-Pesa) transactions aren't stored here and must never be uploaded to
        // Firestore: they stay on the device. Use ExternalTransactionRepository.setCategory.
        require(!com.fintrack.app.core.domain.repository.ExternalTransactionRepository.isExternalId(transaction.id)) {
            "External transaction ${transaction.id} can't be saved as a manual transaction"
        }
        // OFFLINE-FIRST: 1. Update locally first, mark as unsynced
        val now = System.currentTimeMillis()
        // Re-derive isPlanned: the date may have been moved into (or out of) the future
        val updatedTransaction = transaction.copy(updatedAt = now, isPlanned = transaction.date > now)
        val entityToUpdate = updatedTransaction.toEntity()
        transactionDao.updateTransaction(entityToUpdate)
        Log.d("TransactionRepo", "Transaction updated locally: ${transaction.id}")

        // 2. If online, attempt to sync to Firestore immediately
        cloudUid()?.let {
            if (networkRepository.isNetworkAvailable()) {
                try {
                    val encryptedData = toEncryptedMap(updatedTransaction)
                    getUserTransactionsCollection()
                        .document(transaction.id)
                        .set(encryptedData) // Upload with updatedAt
                        .await()
                    transactionDao.markAsSynced(transaction.id)
                    Log.d("TransactionRepo", "Transaction synced to Firestore: ${transaction.id}")
                } catch (e: Exception) {
                    Log.e("TransactionRepo", "Error syncing to Firestore (will retry later): ${e.message}")
                }
            } else {
                Log.d("TransactionRepo", "Offline - update will sync when online")
            }
        }
    }

    override suspend fun deleteTransaction(transactionId: String) {
        val userId = getUserId() ?: throw IllegalStateException("User is not logged in")
        val currentTime = System.currentTimeMillis()
        
        // Soft delete: mark transaction as deleted
        transactionDao.softDelete(transactionId, currentTime)
        Log.d("TransactionRepo", "Transaction soft-deleted locally: $transactionId")
        
        // If sync is allowed and we're online, sync deletion to Firestore
        if (cloudUid() == null) return
        if (networkRepository.isNetworkAvailable()) {
            try {
                getUserTransactionsCollection()
                    .document(transactionId)
                    .set(TransactionSyncMerge.deletionPatch(currentTime), SetOptions.merge())
                    .await()
                transactionDao.markAsSynced(transactionId)
                Log.d("TransactionRepo", "Transaction deletion synced to Firestore: $transactionId")
            } catch (e: Exception) {
                Log.e("TransactionRepo", "Error syncing deletion to Firestore (will retry later): ${e.message}")
            }
        } else {
            Log.d("TransactionRepo", "Offline - deletion will sync when online")
        }
    }

    override fun getTransactionById(transactionId: String): Flow<Transaction?> {
        val userId = getUserId() ?: return kotlinx.coroutines.flow.flowOf(null)
        return transactionDao.getTransactionById(transactionId, userId).map { entity ->
            entity?.toDomain()
        }
    }

    override fun getAllTransactionsPaged(limit: Int): Flow<List<Transaction>> {
        val userId = getUserId() ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return transactionDao.getAllTransactionsPaged(userId, limit).map { entityList ->
            entityList.map { it.toDomain() }
        }
    }

    override fun getTransactionsByDateRange(startDate: Long, endDate: Long): Flow<List<Transaction>> {
        val userId = getUserId() ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return transactionDao.getTransactionsByDateRange(userId, startDate, endDate).map { entityList ->
            // Evaluate "now" per emission (not once at subscription) so planned items start
            // counting once their date passes and the table next changes
            val now = System.currentTimeMillis()
            entityList.map { it.toDomain() }.filter { it.hasOccurred(now) }
        }
    }

    override fun getTransactionsByTypePaged(type: String, limit: Int): Flow<List<Transaction>> {
        val userId = getUserId() ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return transactionDao.getTransactionsByTypePaged(userId, type, limit).map { entityList ->
            entityList.map { it.toDomain() }
        }
    }

    override fun searchTransactions(query: String): Flow<List<Transaction>> {
        val userId = getUserId() ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return transactionDao.searchTransactions(userId, query).map { entityList ->
            entityList.map { it.toDomain() }
        }
    }

    override fun getRecentTransactions(limit: Int): Flow<List<Transaction>> {
        val userId = getUserId() ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return transactionDao.getRecentTransactions(userId, limit).map { entityList ->
            entityList.map { it.toDomain() }
        }
    }
    
    override fun getPlannedTransactions(): Flow<List<Transaction>> {
        val userId = getUserId() ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return transactionDao.getPlannedTransactions(userId).map { entityList ->
            entityList.map { it.toDomain() }
        }
    }


    override suspend fun syncTransactionsFromCloud() {
        val cloudUid = cloudUid() ?: return
        getUserId()?.let { userId ->
            try {
                // Get last sync timestamp (per cloud account)
                val lastSyncTimestamp = syncTimestampManager.getLastTransactionSyncTimestamp(cloudUid)
                val currentSyncTimestamp = System.currentTimeMillis()
                
                Log.d("TransactionRepo", "Incremental sync: fetching transactions updated after $lastSyncTimestamp")
                
                // Query only transactions updated since last sync
                val query = if (lastSyncTimestamp > 0) {
                    // Incremental sync: fetch only changes
                    getUserTransactionsCollection()
                        .whereGreaterThan("updatedAt", lastSyncTimestamp)
                } else {
                    // First sync: fetch all
                    Log.d("TransactionRepo","First sync - fetching all transactions")
                    getUserTransactionsCollection()
                }
                
                val snapshot = query.get().await()

                Log.d("TransactionRepo", "Found ${snapshot.size()} changed transactions")

                // Local changes not yet uploaded must not be overwritten by older cloud copies
                val pendingLocal = transactionDao.getUnsyncedTransactions(userId).associateBy { it.id }

                val entities = snapshot.documents.mapNotNull { doc ->
                    try {
                        if (!TransactionSyncMerge.shouldApplyRemote(pendingLocal[doc.id], doc.getLong("updatedAt"))) {
                            Log.d("TransactionRepo", "Keeping pending local change for ${doc.id}")
                            return@mapNotNull null
                        }

                        val deletedAt = doc.getLong("deletedAt")
                        
                        // If transaction is marked as deleted, delete it locally
                        if (deletedAt != null) {
                            Log.d("TransactionRepo", "Deleting transaction: ${doc.id}")
                            transactionDao.deleteById(doc.id)
                            null // Don't insert deleted items
                        } else {
                            // Normal transaction - insert/update
                            
                            // Decrypt fields
                            val amount = doc.getDouble("amount") ?: run {
                                val encAmount = doc.getString("amount")
                                if (encAmount != null) encryptionManager.decrypt(encAmount).toDoubleOrNull() ?: 0.0 else 0.0
                            }
                            
                            val category = doc.getString("category")?.let { encryptionManager.decrypt(it) } ?: "Uncategorized"
                            val notes = doc.getString("notes")?.let { encryptionManager.decrypt(it) }
                            val paymentMethod = doc.getString("paymentMethod")?.let { encryptionManager.decrypt(it) }
                            // Note: type is usually not encrypted to allow filtering, but we can if we want.
                            // For now keeping type plain for querying if needed, or encrypting it implies we can't query by type easily.
                            // Detailed plan said: amount, category, notes, paymentMethod.
                            
                            val entity = TransactionEntity(
                                id = doc.id,
                                userId = userId,
                                type = doc.getString("type") ?: "",
                                amount = amount,
                                category = category,
                                date = doc.getLong("date") ?: 0L,
                                notes = notes,
                                paymentMethod = paymentMethod,
                                tags = doc.get("tags") as? List<String>,
                                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis(),
                                deletedAt = null,
                                isSynced = true, // Mark as synced since it's from cloud
                                isPlanned = doc.getBoolean("isPlanned") ?: false
                            )
                            Log.d("TransactionRepo", "Mapped transaction: ${entity.id}")
                            entity
                        }
                    } catch (e: Exception) {
                        Log.e("TransactionRepo", "Error mapping document ${doc.id}: ${e.message}", e)
                        null
                    }
                }

                if (entities.isNotEmpty()) {
                    Log.d("TransactionRepo", "Inserting/updating ${entities.size} transactions")
                    transactionDao.insertAll(entities)
                }
                
                // Update last sync timestamp
                syncTimestampManager.setLastTransactionSyncTimestamp(cloudUid, currentSyncTimestamp)
                Log.d("TransactionRepo", "Incremental sync completed successfully")
                
            } catch (e: Exception) {
                Log.e("TransactionRepo", "Sync failed: ${e.message}", e)
            }
        } ?: Log.e("TransactionRepo", "Cannot sync: User ID is null")
    }

    // ============ RECURRING TRANSACTIONS ============

    override suspend fun insertRecurringTransaction(recurringTransaction: RecurringTransaction) {
        val userId = getUserId() ?: throw IllegalStateException("User not logged in")

        // Ensure userId is set
        val transactionWithUserId = recurringTransaction.copy(userId = userId)

        // 1. Save locally
        recurringTransactionDao.insert(transactionWithUserId.toEntity())

        // 2. Save to Firestore (only when sync is allowed)
        if (cloudUid() == null) return
        try {
            val docId = if (recurringTransaction.id == 0) {
                getUserRecurringTransactionsCollection().document().id
            } else {
                recurringTransaction.id.toString()
            }

            val transactionWithUserId = recurringTransaction.copy(userId = userId)
            val encryptedData = toEncryptedRecurringMap(transactionWithUserId)

            getUserRecurringTransactionsCollection()
                .document(docId)
                .set(encryptedData)
                .await()

            Log.d("TransactionRepo", "Recurring transaction saved: $docId")
        } catch (e: Exception) {
            Log.e("TransactionRepo", "Error saving recurring transaction: ${e.message}")
        }
    }

    override suspend fun generateDueRecurringTransactions(now: Long): Int {
        val userId = getUserId() ?: return 0
        var added = 0
        for (entity in recurringTransactionDao.getAllOnce(userId)) {
            val rule = try { entity.toDomain() } catch (e: IllegalArgumentException) { continue } // bad enum text
            val after = rule.lastGeneratedDate
            if (after == null) {
                // Untracked rule (e.g. just pulled from the cloud, where another phone already
                // added its past entries): start tracking from now instead of back-filling
                recurringTransactionDao.setLastGeneratedDate(rule.id, now)
                continue
            }
            val due = com.fintrack.app.core.domain.util.RecurrenceSchedule.dueOccurrences(
                rule.startDate, rule.frequency, after = after, now = now
            )
            for (occurrence in due) {
                insertTransaction(
                    Transaction(
                        id = com.fintrack.app.core.domain.util.RecurrenceSchedule.occurrenceId(rule, occurrence),
                        userId = userId,
                        type = rule.type,
                        amount = rule.amount,
                        category = rule.category,
                        date = occurrence,
                        notes = rule.notes,
                        paymentMethod = null,
                        tags = null
                    )
                )
                // Recorded per entry, so a crash part-way never re-adds the ones already done
                recurringTransactionDao.setLastGeneratedDate(rule.id, occurrence)
                added++
            }
        }
        return added
    }

    override fun getAllRecurringTransactions(): Flow<List<RecurringTransaction>> {
        val userId = getUserId() ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return recurringTransactionDao.getAllRecurringTransactions(userId).map { entityList ->
            entityList.map { it.toDomain() }
        }
    }

    override suspend fun deleteRecurringTransaction(recurringTransaction: RecurringTransaction) {
        val userId = getUserId() ?: return

        // 1. Delete locally
        recurringTransactionDao.deleteById(recurringTransaction.id)
        Log.d("TransactionRepo", "Deleted recurring transaction locally: ${recurringTransaction.id}")

        // 2. Delete from Firestore (only when sync is allowed)
        if (cloudUid() == null) return
        try {
            getUserRecurringTransactionsCollection()
                .document(recurringTransaction.id.toString())
                .delete()
                .await()

            Log.d("TransactionRepo", "Recurring transaction deleted: ${recurringTransaction.id}")
        } catch (e: Exception) {
            Log.e("TransactionRepo", "Error deleting recurring transaction: ${e.message}")
        }
    }

    override suspend fun syncRecurringTransactionsFromCloud() {
        if (cloudUid() == null) return
        getUserId()?.let { userId ->
            try {
                Log.d("TransactionRepo", "Starting recurring transactions sync for user: $userId")
                val snapshot = getUserRecurringTransactionsCollection().get().await()

                Log.d("TransactionRepo", "Found ${snapshot.size()} recurring transactions in Firestore")

                val entities = snapshot.documents.mapNotNull { doc ->
                    try {
                        val amount = doc.getDouble("amount") ?: run {
                            val encAmount = doc.getString("amount")
                            if (encAmount != null) encryptionManager.decrypt(encAmount).toDoubleOrNull() ?: 0.0 else 0.0
                        }
                        
                        val category = doc.getString("category")?.let { encryptionManager.decrypt(it) } ?: "Uncategorized"
                        val notes = doc.getString("notes")?.let { encryptionManager.decrypt(it) }
                        
                        val entity = RecurringTransactionEntity(
                            id = doc.id.toIntOrNull() ?: 0,
                            userId = userId,
                            type = doc.getString("type") ?: "",
                            amount = amount,
                            category = category,
                            startDate = doc.getLong("startDate") ?: 0L,
                            frequency = doc.getString("frequency") ?: "",
                            notes = notes
                        )
                        Log.d("TransactionRepo", "Mapped recurring transaction: ${entity.id}")
                        entity
                    } catch (e: Exception) {
                        Log.e("TransactionRepo", "Error mapping document ${doc.id}: ${e.message}", e)
                        null
                    }
                }

                if (entities.isNotEmpty()) {
                    // Cloud doc IDs aren't Room row IDs, so every pull used to add the same rules
                    // again. Skip rules this phone already has (same type, category, frequency, start).
                    fun RecurringTransactionEntity.contentKey() = "$type|$category|$frequency|$startDate"
                    val existing = recurringTransactionDao.getAllOnce(userId).map { it.contentKey() }.toMutableSet()
                    val newOnes = entities.filter { existing.add(it.contentKey()) }
                    Log.d("TransactionRepo", "Inserting ${newOnes.size} new recurring transactions into Room")
                    newOnes.forEach { recurringTransactionDao.insert(it) }
                    Log.d("TransactionRepo", "Recurring transactions sync completed")
                } else {
                    Log.w("TransactionRepo", "No valid recurring transactions to sync")
                }
            } catch (e: Exception) {
                Log.e("TransactionRepo", "Recurring transactions sync failed: ${e.message}", e)
            }
        } ?: Log.e("TransactionRepo", "Cannot sync: User ID is null")
    }

    override suspend fun syncUnsyncedTransactions() {
        if (cloudUid() == null) {
            Log.d("TransactionRepo", "Cloud sync not enabled, skipping sync")
            return
        }
        val userId = getUserId() ?: run {
            Log.e("TransactionRepo", "Cannot sync: User not logged in")
            return
        }

        if (!networkRepository.isNetworkAvailable()) {
            Log.d("TransactionRepo", "Network unavailable, skipping sync")
            return
        }

        try {
            val unsyncedTransactions = transactionDao.getUnsyncedTransactions(userId)
            Log.d("TransactionRepo", "Found ${unsyncedTransactions.size} unsynced transactions")

            unsyncedTransactions.forEach { entity ->
                try {
                    // Check if transaction is deleted
                    if (entity.deletedAt != null) {
                        // For deleted transactions, just update the deletedAt field
                        getUserTransactionsCollection()
                            .document(entity.id)
                            .set(TransactionSyncMerge.deletionPatch(entity.deletedAt), SetOptions.merge())
                            .await()
                        Log.d("TransactionRepo", "Synced deletion for transaction: ${entity.id}")
                    } else {
                        // For normal transactions, sync the full document
                        val transaction = entity.toDomain().copy(
                            updatedAt = System.currentTimeMillis()
                        )
                        
                        val encryptedData = toEncryptedMap(transaction)
                        
                        getUserTransactionsCollection()
                            .document(entity.id)
                            .set(encryptedData) // Upload with updatedAt
                            .await()
                        Log.d("TransactionRepo", "Synced transaction: ${entity.id}")
                    }
                    
                    // Mark as synced after successful upload
                    transactionDao.markAsSynced(entity.id)
                } catch (e: Exception) {
                    Log.e("TransactionRepo", "Failed to sync transaction ${entity.id}: ${e.message}")
                }
            }

            Log.d("TransactionRepo", "Sync completed")
        } catch (e: Exception) {
            Log.e("TransactionRepo", "Error during sync: ${e.message}", e)
        }
    }


    private suspend fun toEncryptedMap(transaction: Transaction): Map<String, Any?> {
        return hashMapOf(
            "id" to transaction.id,
            "userId" to transaction.userId,
            "type" to transaction.type.name,
            "amount" to encryptionManager.encrypt(transaction.amount.toString()),
            "category" to encryptionManager.encrypt(transaction.category),
            "date" to transaction.date,
            "notes" to transaction.notes?.let { encryptionManager.encrypt(it) },
            "paymentMethod" to transaction.paymentMethod?.let { encryptionManager.encrypt(it) },
            "tags" to transaction.tags,
            "isPlanned" to transaction.isPlanned,
            "updatedAt" to transaction.updatedAt,
            "deletedAt" to transaction.deletedAt
        )
    }

    private suspend fun toEncryptedRecurringMap(transaction: RecurringTransaction): Map<String, Any?> {
        return hashMapOf(
            "id" to transaction.id,
            "userId" to transaction.userId,
            "type" to transaction.type.name,
            "amount" to encryptionManager.encrypt(transaction.amount.toString()),
            "category" to encryptionManager.encrypt(transaction.category),
            "startDate" to transaction.startDate,
            "frequency" to transaction.frequency.name,
            "notes" to transaction.notes?.let { encryptionManager.encrypt(it) }
        )
    }
}
