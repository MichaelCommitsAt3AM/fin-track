package com.fintrack.app.core.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fintrack.app.core.domain.repository.TransactionRepository
import com.fintrack.app.core.profile.ProfileManager
import com.fintrack.app.core.util.AppLogger
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Adds the entries of recurring transactions that have come due. Runs daily and once at app
 * start, so entries also catch up after the phone was off or the app wasn't opened for a while.
 */
@HiltWorker
class RecurringTransactionWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val transactionRepository: TransactionRepository,
    private val profileManager: ProfileManager
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (profileManager.profileId() == null) return Result.success() // nobody signed in yet
        return try {
            val added = transactionRepository.generateDueRecurringTransactions()
            AppLogger.d(TAG, "Added $added recurring transaction(s)")
            Result.success()
        } catch (e: Exception) {
            AppLogger.e(TAG, "Recurring generation failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "RecurringWorker"
        const val PERIODIC_WORK_NAME = "RecurringTransactions"
        const val CATCH_UP_WORK_NAME = "RecurringTransactionsCatchUp"
    }
}
