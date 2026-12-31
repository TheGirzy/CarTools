package app.odo.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.util.UUID

enum class TripType { BUSINESS, PRIVATE }

enum class TripSource { TRACKED, MANUAL, GAP, IMPORTED }

enum class BodyShape { HATCHBACK, ESTATE, SEDAN, SUV, VAN }

enum class FuelKind { PETROL, DIESEL, ELECTRIC, HYBRID }

enum class ParkingSource { DRIVE, HERE, MAP }

fun newId(): String = UUID.randomUUID().toString()

@Serializable
@Entity(tableName = "cars")
data class Car(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val plate: String = "",
    val make: String = "",
    val model: String = "",
    val color: Int,
    val shape: BodyShape = BodyShape.HATCHBACK,
    val fuel: FuelKind = FuelKind.PETROL,
    val initialOdo: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val leaseStart: Long? = null,
    val leaseEnd: Long? = null,
    val leaseKmPerYear: Int? = null,
    val leaseStartOdo: Int? = null,
    val excessCentsPerKm: Int? = null,
    val privateLimitKm: Int? = null,
    val bluetoothAddress: String? = null,
    val bluetoothName: String? = null,
)

@Serializable
@Entity(
    tableName = "trips",
    foreignKeys = [ForeignKey(Car::class, ["id"], ["carId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("carId")],
)
data class Trip(
    @PrimaryKey val id: String = newId(),
    val carId: String,
    val type: TripType,
    val startTime: Long,
    val endTime: Long,
    val startOdo: Int,
    val endOdo: Int,
    val startAddress: String? = null,
    val startLat: Double? = null,
    val startLon: Double? = null,
    val endAddress: String? = null,
    val endLat: Double? = null,
    val endLon: Double? = null,
    val purpose: String = "",
    val privateDetourKm: Int = 0,
    val gpsMeters: Int? = null,
    val route: String? = null,
    val source: TripSource = TripSource.TRACKED,
) {
    val km: Int get() = endOdo - startOdo
    val privateKm: Int get() = if (type == TripType.PRIVATE) km else privateDetourKm.coerceIn(0, km)
    val businessKm: Int get() = km - privateKm
}

@Entity(tableName = "active_drive")
data class ActiveDrive(
    @PrimaryKey val slot: Int = 0,
    val carId: String,
    val type: TripType,
    val startTime: Long,
    val startOdo: Int,
    val startAddress: String? = null,
    val startLat: Double? = null,
    val startLon: Double? = null,
    val stoppedAt: Long? = null,
    val endAddress: String? = null,
    val endLat: Double? = null,
    val endLon: Double? = null,
    val gpsMeters: Double = 0.0,
)

@Entity(tableName = "route_points")
data class RoutePoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lat: Double,
    val lon: Double,
    val time: Long,
)

@Serializable
@Entity(
    tableName = "parking_spots",
    foreignKeys = [ForeignKey(Car::class, ["id"], ["carId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("carId")],
)
data class ParkingSpot(
    @PrimaryKey val id: String = newId(),
    val carId: String,
    val lat: Double,
    val lon: Double,
    val address: String? = null,
    val time: Long,
    val source: ParkingSource,
    val note: String = "",
    val photo: String? = null,
    val timerEnd: Long? = null,
)

@Serializable
@Entity(
    tableName = "fuel_entries",
    foreignKeys = [ForeignKey(Car::class, ["id"], ["carId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("carId")],
)
data class FuelEntry(
    @PrimaryKey val id: String = newId(),
    val carId: String,
    val time: Long,
    val odo: Int,
    val amount: Double,
    val costCents: Int,
    val full: Boolean,
)

@Serializable
@Entity(
    tableName = "care_items",
    foreignKeys = [ForeignKey(Car::class, ["id"], ["carId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("carId")],
)
data class CareItem(
    @PrimaryKey val id: String = newId(),
    val carId: String,
    val title: String,
    val dueDay: Long? = null,
    val dueOdo: Int? = null,
    val doneAt: Long? = null,
)

@Serializable
@Entity(tableName = "places")
data class Place(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val lat: Double,
    val lon: Double,
    val address: String? = null,
)
