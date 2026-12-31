package app.odo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.odo.data.Car
import app.odo.data.TripSource
import app.odo.data.TripType
import app.odo.device.DriveService
import app.odo.logic.LatLon
import app.odo.logic.currentOdo
import app.odo.logic.latestTrip
import app.odo.ui.finder.FinderScreen
import app.odo.ui.garage.CarEditor
import app.odo.ui.garage.CarSwitcher
import app.odo.ui.home.DrivingScreen
import app.odo.ui.home.FinishScreen
import app.odo.ui.home.HomeScreen
import app.odo.ui.home.StartSheet
import app.odo.ui.theme.Odo
import app.odo.ui.tools.CareScreen
import app.odo.ui.tools.FuelScreen
import app.odo.ui.tools.LeaseScreen
import app.odo.ui.tools.PlacesScreen
import app.odo.ui.tools.SettingsScreen
import app.odo.ui.tools.ToolsScreen
import app.odo.ui.trips.AddTripSheet
import app.odo.ui.trips.ExportScreen
import app.odo.ui.trips.TripDetail
import app.odo.ui.trips.TripsScreen

sealed interface Request {
    data class Start(val carId: String?, val type: TripType?) : Request
    data object Stop : Request
    data object Find : Request
    data object Home : Request
}

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Rounded.Home),
    TRIPS("trips", "Trips", Icons.Rounded.Route),
    FINDER("finder", "Car Finder", Icons.Rounded.LocationOn),
    TOOLS("tools", "Tools", Icons.Rounded.GridView),
}

private fun NavHostController.openTab(tab: String) {
    if (tab == "home") {
        popBackStack("home", inclusive = false, saveState = true)
        return
    }
    navigate(tab) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun OdoRoot(model: OdoViewModel, request: Request?, onHandled: () -> Unit) {
    val garage by model.garage.collectAsStateWithLifecycle()
    val ready = garage
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        model.messages.collect { message ->
            val answer = snackbar.showSnackbar(message.text, message.action, duration = if (message.action == null) SnackbarDuration.Short else SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) message.onAction?.invoke()
        }
    }
    Box(Modifier.fillMaxSize().background(Odo.colors.background)) {
        val car = ready?.selected
        when {
            ready == null -> Unit
            car == null -> Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = Odo.colors.background) { inner ->
                Box(Modifier.padding(inner)) {
                    CarEditor(null, true, false, null, { new, inspection -> model.saveCar(new, true, inspection) }, model::restoreBackup) {}
                }
            }
            else -> OdoPages(model, ready.cars, car, request, onHandled, snackbar)
        }
    }
}

@Composable
private fun OdoPages(model: OdoViewModel, cars: List<Car>, car: Car, request: Request?, onHandled: () -> Unit, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val storedTrips by model.trips.collectAsStateWithLifecycle()
    val trips = storedTrips.orEmpty().filter { it.carId == car.id }
    val odometer by model.odometer.collectAsStateWithLifecycle()
    val drive by model.drive.collectAsStateWithLifecycle()
    val driveRoute by model.route.collectAsStateWithLifecycle()
    val care by model.care.collectAsStateWithLifecycle()
    val locating by model.app.controller.locating.collectAsStateWithLifecycle()
    val location = rememberLocationAccess(model)
    var switching by remember { mutableStateOf(false) }
    var starting by rememberSaveable { mutableStateOf(false) }
    var suggested by rememberSaveable { mutableStateOf<TripType?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(request) {
        when (request) {
            null -> return@LaunchedEffect
            is Request.Start -> {
                nav.openTab("home")
                request.carId?.let(model::selectCar)
                suggested = request.type
                if (model.app.drives.current() == null) starting = true
            }
            Request.Stop -> {
                nav.openTab("home")
                if (model.app.drives.current()?.stoppedAt == null) model.stopDrive()
            }
            Request.Find -> nav.openTab("finder")
            Request.Home -> nav.openTab("home")
        }
        onHandled()
    }

    Scaffold(
        containerColor = Odo.colors.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (Tab.entries.any { it.route == route }) {
                NavigationBar(containerColor = Odo.colors.card) {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.openTab(tab.route) },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(tab.label, style = Odo.type.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Odo.colors.onBright, indicatorColor = Odo.colors.brand,
                                selectedTextColor = Odo.colors.text, unselectedIconColor = Odo.colors.muted, unselectedTextColor = Odo.colors.muted,
                            ),
                        )
                    }
                }
            }
        },
    ) { inner ->
        val back: () -> Unit = { nav.popBackStack() }
        NavHost(nav, "home", Modifier.padding(inner)) {
            composable("home") {
                val active = drive
                val activeCar = active?.let { cars.find { car -> car.id == it.carId } }
                when {
                    active == null || activeCar == null -> HomeScreen(
                        car, odometer, trips, care, { switching = true }, { suggested = null; starting = true },
                        { nav.openTab("trips") }, { nav.navigate("trip/${it.id}") }, { nav.navigate("care") },
                    )
                    active.stoppedAt == null -> DrivingScreen(
                        activeCar, active, driveRoute, locating, location.ready, { location.fix(context) { DriveService.start(model.app) } },
                        model::setDriveType, model::stopDrive, model::discardDrive,
                    )
                    else -> FinishScreen(
                        active, locating,
                        trips.filter { it.type == active.type && it.source != TripSource.GAP }.map { it.purpose }.filter { it.isNotBlank() }.distinct().take(5),
                        model::setDriveType, model::finishDrive, model::resumeDrive, model::discardDrive,
                    )
                }
            }
            composable("trips") {
                TripsScreen(trips, odometer, { nav.navigate("trip/${it.id}") }, { adding = true }, { nav.navigate("export") })
            }
            composable("trip/{id}") { page ->
                val trip = trips.find { it.id == page.arguments?.getString("id") }
                if (trip != null) {
                    TripDetail(trip, latestTrip(trips)?.id == trip.id, currentOdo(car, trips - trip), back, model::updateTrip) {
                        nav.popBackStack()
                        model.deleteLatest(trip)
                    }
                }
            }
            composable("export") {
                val driver by model.app.settings.driverName.collectAsStateWithLifecycle()
                ExportScreen(model, car, trips, driver, back)
            }
            composable("finder") {
                val spots by model.parking.collectAsStateWithLifecycle()
                val active = drive?.takeIf { it.carId == car.id }
                val end = active?.endLat?.let { lat -> active.endLon?.let { LatLon(lat, it) } }
                val start = active?.startLat?.let { lat -> active.startLon?.let { LatLon(lat, it) } }
                FinderScreen(model, car, spots.filter { it.carId == car.id }, end ?: driveRoute.lastOrNull() ?: start, active != null, location::ask)
            }
            composable("tools") { ToolsScreen(car, { nav.navigate(it) }) }
            composable("lease") { LeaseScreen(car, odometer, trips, { model.saveCar(it, false) }, back) }
            composable("fuel") {
                val fuel by model.fuel.collectAsStateWithLifecycle()
                FuelScreen(car, odometer, fuel, model::saveFuel, model::deleteFuel, back)
            }
            composable("care") { CareScreen(car.id, odometer, care, model::saveCare, model::deleteCare, back) }
            composable("places") {
                val places by model.places.collectAsStateWithLifecycle()
                PlacesScreen(model, places, trips.firstOrNull { it.endLat != null }?.let { LatLon(it.endLat!!, it.endLon!!) }, back)
            }
            composable("settings") { SettingsScreen(model, back) }
            composable("car/new") {
                CarEditor(null, false, false, back, { new, inspection -> model.saveCar(new, true, inspection); nav.openTab("home") }) {}
            }
            composable("car/{id}") { page ->
                val edited = cars.find { it.id == page.arguments?.getString("id") }
                if (edited != null) {
                    val fixed = edited.id != car.id || storedTrips == null || trips.isNotEmpty() || drive?.carId == edited.id
                    CarEditor(edited, false, fixed, back, { new, _ -> model.saveCar(new, false); nav.popBackStack() }) {
                        nav.popBackStack()
                        model.deleteCar(edited)
                    }
                }
            }
        }
    }

    if (switching) {
        CarSwitcher(
            cars, car, { switching = false; model.selectCar(it.id) }, { switching = false; nav.navigate("car/${it.id}") },
            { switching = false; nav.navigate("car/new") }, { switching = false },
        )
    }
    if (starting && drive == null && storedTrips != null) {
        StartSheet(
            odometer, suggested,
            { type, odo, missing ->
                starting = false
                location.ask { model.startDrive(car, type, odo, missing) }
            },
            { starting = false },
        )
    }
    if (adding) AddTripSheet(car.id, odometer, { adding = false; model.addTrip(it) }, { adding = false })
}
