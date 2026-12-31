package app.odo.ui.garage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odo.data.Car
import app.odo.ui.parts.Plate
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.SmallCar
import app.odo.ui.parts.ToyCard
import app.odo.ui.theme.Odo

@Composable
fun CarSwitcher(cars: List<Car>, selected: Car, onSelect: (Car) -> Unit, onEdit: (Car) -> Unit, onAdd: () -> Unit, onDismiss: () -> Unit) {
    Sheet("My cars", onDismiss) {
        cars.forEach { car ->
            ToyCard(onClick = { onSelect(car) }, padding = 12.dp, color = if (car.id == selected.id) Odo.colors.raised else Odo.colors.card) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallCar(Color(car.color), car.shape, Modifier.width(84.dp).height(46.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(car.name, style = Odo.type.titleMedium, color = Odo.colors.text)
                        Plate(car.plate)
                    }
                    if (car.id == selected.id) Icon(Icons.Rounded.CheckCircle, "Selected", tint = Odo.colors.good)
                    IconButton({ onEdit(car) }) { Icon(Icons.Rounded.Edit, "Edit ${car.name}", tint = Odo.colors.muted) }
                }
            }
        }
        QuietButton("Add a car", onAdd, Modifier.fillMaxWidth(), Icons.Rounded.Add)
    }
}
