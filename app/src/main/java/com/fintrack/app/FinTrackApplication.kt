package com.fintrack.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.fintrack.app.core.worker.BudgetCheckWorker
import com.fintrack.app.core.worker.DebtCheckWorker
import com.fintrack.app.core.worker.GoalCheckWorker
import com.fintrack.app.core.worker.TransactionSyncWorker
import com.fintrack.app.core.worker.WorkerScheduler
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class FinTrackApplication : Application(), Configuration.Provider {
    
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var workerScheduler: WorkerScheduler
    @Inject lateinit var cloudSyncScheduler: com.fintrack.app.core.worker.CloudSyncScheduler
    @Inject lateinit var profileManager: com.fintrack.app.core.profile.ProfileManager

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // Load (and, on the first run after the update, migrate) the profile before any UI or
        // worker needs profileId() in non-suspending code.
        profileManager.profileId()
        scheduleWorkers()
    }

    private fun scheduleWorkers() {
        val workManager = WorkManager.getInstance(this)

        // Cloud sync workers are scheduled by CloudSyncScheduler, only while sync is allowed.
        cloudSyncScheduler.start()

        // Schedule Budget Check (Daily)
        val budgetWork = PeriodicWorkRequestBuilder<BudgetCheckWorker>(1, TimeUnit.DAYS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            "BudgetCheck",
            ExistingPeriodicWorkPolicy.KEEP,
            budgetWork
        )

        // Schedule Goal Check (Daily)
        val goalWork = PeriodicWorkRequestBuilder<GoalCheckWorker>(1, TimeUnit.DAYS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            "GoalCheck",
            ExistingPeriodicWorkPolicy.KEEP,
            goalWork
        )

        // Schedule Debt Check (Daily)
        val debtWork = PeriodicWorkRequestBuilder<DebtCheckWorker>(1, TimeUnit.DAYS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            "DebtCheck",
            ExistingPeriodicWorkPolicy.KEEP,
            debtWork
        )

        // Recurring transactions: daily, plus a catch-up run now for anything that came due
        // while the app wasn't running
        workManager.enqueueUniquePeriodicWork(
            com.fintrack.app.core.worker.RecurringTransactionWorker.PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<com.fintrack.app.core.worker.RecurringTransactionWorker>(1, TimeUnit.DAYS).build()
        )
        workManager.enqueueUniqueWork(
            com.fintrack.app.core.worker.RecurringTransactionWorker.CATCH_UP_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<com.fintrack.app.core.worker.RecurringTransactionWorker>().build()
        )

        // Schedule Monthly M-Pesa Cost Check (Delegated to flavor-specific implementation)
        workerScheduler.schedule(this)
    }
}