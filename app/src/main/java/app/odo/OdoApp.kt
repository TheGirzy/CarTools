package app.odo

import android.app.Application
import app.odo.data.BackupRepository
import app.odo.data.DriveRepository
import app.odo.data.OdoDatabase
import app.odo.data.Settings
import app.odo.data.TripRepository
import app.odo.device.AddressFinder
import app.odo.device.CareWorker
import app.odo.device.DriveController
import app.odo.device.LocationReader
import app.odo.device.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class OdoApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db by lazy { OdoDatabase.open(this) }
    val settings by lazy { Settings(this) }
    val trips by lazy { TripRepository(db) }
    val drives by lazy { DriveRepository(db, trips, settings) }
    val backups by lazy { BackupRepository(db) }
    val locations by lazy { LocationReader(this) }
    val addresses by lazy { AddressFinder(this, db.places()) }
    val controller by lazy { DriveController(this, scope, db, drives, locations, addresses) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        CareWorker.schedule(this)
    }
}
