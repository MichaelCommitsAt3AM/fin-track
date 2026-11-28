package com.fintrack.app.core.domain.repository

import com.fintrack.app.core.domain.model.RecurringTransaction
import com.fintrack.app.core.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

// The "contract" for handling transaction data
interface TransactionRepository {

    suspend fun insertTransaction(transaction: Transaction)

    suspend fun updateTransaction(transaction: Transaction)

    suspend fun deleteTransaction(transactionId: String)
    
    fun getTransactionById(transactionId: String): Flow<Transaction?>

    // Using Flow to get real-time updates in the UI
    fun getAllTransactionsPaged(limit: Int): Flow<List<Transaction>>

    /**
     * Transactions dated within [startDate]..[endDate] that have already happened
     * (future-dated/planned ones are excluded; see [Transaction.hasOccurred]).
     */
    fun getTransactionsByDateRange(startDate: Long, endDate: Long): Flow<List<Transaction>>

    fun getTransactionsByTypePaged(type: String, limit: Int): Flow<List<Transaction>>

    fun searchTransactions(query: String): Flow<List<Transaction>>

    // Fetch the latest N transactions (eg limit = 3)
    fun getRecentTransactions(limit: Int): Flow<List<Transaction>>
    
    // Fetch planned (future-dated) transactions
    fun getPlannedTransactions(): Flow<List<Transaction>>

    fun getAllRecurringTransactions(): Flow<List<RecurringTransaction>>

    suspend fun deleteRecurringTransaction(recurringTransaction: RecurringTransaction)

    suspend fun insertRecurringTransaction(recurringTransaction: RecurringTransaction)

    /**
     * Adds a transaction for every recurring occurrence that has come due since the last run.
     * @return how many transactions were added.
     */
    suspend fun generateDueRecurringTransactions(now: Long = System.currentTimeMillis()): Int

    suspend fun syncTransactionsFromCloud()

    suspend fun syncRecurringTransactionsFromCloud() // ADD THIS
    
    suspend fun syncUnsyncedTransactions() // Sync local unsynced transactions to cloud

}