package app.odo.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CarDao {
    @Query("SELECT * FROM cars ORDER BY createdAt")
    fun watchAll(): Flow<List<Car>>

    @Query("SELECT * FROM cars ORDER BY createdAt")
    suspend fun all(): List<Car>

    @Query("SELECT * FROM cars WHERE id = :id")
    suspend fun find(id: String): Car?

    @Upsert
    suspend fun save(car: Car)

    @Query("DELETE FROM cars WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trips WHERE carId = :carId ORDER BY endOdo DESC, endTime DESC")
    fun watch(carId: String): Flow<List<Trip>>

    @Query("SELECT * FROM trips WHERE carId = :carId ORDER BY endOdo DESC, endTime DESC")
    suspend fun forCar(carId: String): List<Trip>

    @Query("SELECT * FROM trips")
    suspend fun all(): List<Trip>

    @Query("SELECT id FROM trips")
    suspend fun allIds(): List<String>

    @Query("SELECT * FROM trips WHERE (startLat IS NOT NULL AND startAddress IS NULL) OR (endLat IS NOT NULL AND endAddress IS NULL)")
    suspend fun withoutAddress(): List<Trip>

    @Query("UPDATE trips SET startAddress = :address WHERE id = :id AND startAddress IS NULL")
    suspend fun fillStartAddress(id: String, address: String)

    @Query("UPDATE trips SET endAddress = :address WHERE id = :id AND endAddress IS NULL")
    suspend fun fillEndAddress(id: String, address: String)

    @Insert
    suspend fun insert(trips: List<Trip>)

    @Update
    suspend fun update(trip: Trip)

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface DriveDao {
    @Query("SELECT * FROM active_drive WHERE slot = 0")
    fun watch(): Flow<ActiveDrive?>

    @Query("SELECT * FROM active_drive WHERE slot = 0")
    suspend fun current(): ActiveDrive?

    @Upsert
    suspend fun save(drive: ActiveDrive)

    @Query("DELETE FROM active_drive")
    suspend fun clear()

    @Query("SELECT * FROM route_points ORDER BY id")
    fun watchPoints(): Flow<List<RoutePoint>>

    @Query("SELECT * FROM route_points ORDER BY id")
    suspend fun points(): List<RoutePoint>

    @Insert
    suspend fun addPoint(point: RoutePoint)

    @Query("DELETE FROM route_points")
    suspend fun clearPoints()
}

@Dao
interface ParkingDao {
    @Query("SELECT * FROM parking_spots WHERE carId = :carId ORDER BY time DESC")
    fun watch(carId: String): Flow<List<ParkingSpot>>

    @Query("SELECT * FROM parking_spots")
    suspend fun all(): List<ParkingSpot>

    @Query("SELECT * FROM parking_spots WHERE timerEnd IS NOT NULL")
    suspend fun withTimer(): List<ParkingSpot>

    @Query("SELECT * FROM parking_spots WHERE id = :id")
    suspend fun find(id: String): ParkingSpot?

    @Query("SELECT * FROM parking_spots WHERE address IS NULL")
    suspend fun withoutAddress(): List<ParkingSpot>

    @Query("UPDATE parking_spots SET address = :address WHERE id = :id AND address IS NULL")
    suspend fun fillAddress(id: String, address: String)

    @Upsert
    suspend fun save(spot: ParkingSpot)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMissing(spots: List<ParkingSpot>)

    @Query("DELETE FROM parking_spots WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CareDao {
    @Query("SELECT * FROM fuel_entries WHERE carId = :carId ORDER BY odo DESC, time DESC")
    fun watchFuel(carId: String): Flow<List<FuelEntry>>

    @Query("SELECT * FROM fuel_entries")
    suspend fun allFuel(): List<FuelEntry>

    @Upsert
    suspend fun saveFuel(entry: FuelEntry)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMissingFuel(entries: List<FuelEntry>)

    @Query("DELETE FROM fuel_entries WHERE id = :id")
    suspend fun deleteFuel(id: String)

    @Query("SELECT * FROM care_items WHERE carId = :carId")
    fun watchItems(carId: String): Flow<List<CareItem>>

    @Query("SELECT * FROM care_items")
    suspend fun allItems(): List<CareItem>

    @Upsert
    suspend fun saveItem(item: CareItem)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMissingItems(items: List<CareItem>)

    @Query("DELETE FROM care_items WHERE id = :id")
    suspend fun deleteItem(id: String)
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY name")
    fun watch(): Flow<List<Place>>

    @Query("SELECT * FROM places")
    suspend fun all(): List<Place>

    @Upsert
    suspend fun save(place: Place)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMissing(places: List<Place>)

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(
    entities = [
        Car::class, Trip::class, ActiveDrive::class, RoutePoint::class,
        ParkingSpot::class, FuelEntry::class, CareItem::class, Place::class,
    ],
    version = 1,
)
abstract class OdoDatabase : RoomDatabase() {
    abstract fun cars(): CarDao
    abstract fun trips(): TripDao
    abstract fun drive(): DriveDao
    abstract fun parking(): ParkingDao
    abstract fun care(): CareDao
    abstract fun places(): PlaceDao

    companion object {
        fun open(context: Context): OdoDatabase =
            Room.databaseBuilder(context, OdoDatabase::class.java, "odo.db").build()
    }
}
