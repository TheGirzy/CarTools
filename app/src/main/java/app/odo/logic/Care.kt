package app.odo.logic

import app.odo.data.CareItem
import java.time.LocalDate

enum class CareState { LATE, SOON, PLANNED, DONE }

private const val SOON_DAYS = 30L
private const val SOON_KM = 1000

fun careState(item: CareItem, odo: Int, today: LocalDate): CareState {
    if (item.doneAt != null) return CareState.DONE
    val day = item.dueDay?.let(LocalDate::ofEpochDay)
    val late = (day != null && day < today) || (item.dueOdo != null && odo >= item.dueOdo)
    val soon = (day != null && day <= today.plusDays(SOON_DAYS)) || (item.dueOdo != null && odo >= item.dueOdo - SOON_KM)
    return when {
        late -> CareState.LATE
        soon -> CareState.SOON
        else -> CareState.PLANNED
    }
}
