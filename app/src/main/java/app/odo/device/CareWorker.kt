package app.odo.device

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.odo.OdoApp
import app.odo.logic.CareState
import app.odo.logic.careState
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class CareWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as OdoApp
        val today = LocalDate.now()
        val due = app.db.cars().all().flatMap { car ->
            val odo = app.trips.odometer(car)
            app.db.care().watchItems(car.id).first()
                .filter { careState(it, odo, today).let { state -> state == CareState.SOON || state == CareState.LATE } }
                .map { "${car.name}: ${it.title}" }
        }
        if (due.isNotEmpty()) Notifications.care(applicationContext, due.joinToString(", "))
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "care", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<CareWorker>(3, TimeUnit.DAYS).setInitialDelay(12, TimeUnit.HOURS).build(),
            )
        }
    }
}
