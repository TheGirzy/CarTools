package app.odo.ui.parts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.Gravity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.odo.logic.LatLon
import app.odo.ui.theme.Odo
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

enum class MarkKind { CAR, ME, START, END }

data class Mark(val at: LatLon, val kind: MarkKind)

data class Focus(val points: List<LatLon>, val zoom: Double = 16.0, val key: Any? = null)

private const val MARKS = "odo-marks"
private const val ROUTE = "odo-route"
private const val DARK_STYLE = "https://tiles.openfreemap.org/styles/fiord"
private const val LIGHT_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private val Netherlands = LatLng(52.15, 5.3)

private fun LatLon.toMap() = LatLng(lat, lon)

private fun LatLon.toPoint() = Point.fromLngLat(lon, lat)

@Composable
fun OdoMap(
    modifier: Modifier = Modifier,
    marks: List<Mark> = emptyList(),
    route: List<LatLon> = emptyList(),
    focus: Focus? = null,
    interactive: Boolean = true,
    onCenter: ((LatLon) -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val dark = Odo.colors.dark
    val routeColor = Odo.colors.brand.toArgb()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val report by rememberUpdatedState(onCenter)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    val view = remember { createMapView(context, interactive, density) }

    DisposableEffect(view, lifecycle) {
        view.onCreate(null)
        var closed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        view.getMapAsync { ready ->
            if (closed) return@getMapAsync
            ready.uiSettings.setAllGesturesEnabled(interactive)
            ready.uiSettings.isRotateGesturesEnabled = false
            ready.uiSettings.isTiltGesturesEnabled = false
            ready.addOnCameraIdleListener {
                ready.cameraPosition.target?.let { report?.invoke(LatLon(it.latitude, it.longitude)) }
            }
            map = ready
        }
        onDispose {
            closed = true
            map = null
            style = null
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }

    DisposableEffect(map, dark) {
        val ready = map
        style = null
        if (ready == null) return@DisposableEffect onDispose { }
        val use = { loaded: Style ->
            prepare(loaded, density, routeColor)
            style = loaded
        }
        val fallback = MapView.OnDidFailLoadingMapListener {
            if (style == null) ready.setStyle(Style.Builder().fromJson(plainStyle(dark))) { use(it) }
        }
        view.addOnDidFailLoadingMapListener(fallback)
        ready.setStyle(Style.Builder().fromUri(if (dark) DARK_STYLE else LIGHT_STYLE)) { use(it) }
        onDispose { view.removeOnDidFailLoadingMapListener(fallback) }
    }

    LaunchedEffect(style, marks) {
        val features = marks.map { mark ->
            Feature.fromGeometry(mark.at.toPoint()).apply { addStringProperty("kind", mark.kind.name) }
        }
        style?.getSourceAs<GeoJsonSource>(MARKS)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    LaunchedEffect(style, route) {
        val line = if (route.size > 1) listOf(Feature.fromGeometry(LineString.fromLngLats(route.map { it.toPoint() }))) else emptyList()
        style?.getSourceAs<GeoJsonSource>(ROUTE)?.setGeoJson(FeatureCollection.fromFeatures(line))
    }

    LaunchedEffect(map, focus) {
        val ready = map ?: return@LaunchedEffect
        val points = focus?.points.orEmpty().distinct()
        if (points.isEmpty() || focus == null) return@LaunchedEffect
        val spread = points.size > 1 && points.any { app.odo.logic.metersBetween(it, points.first()) > 60 }
        val update = if (spread) {
            val bounds = LatLngBounds.Builder().includes(points.map { it.toMap() }).build()
            val edge = (52 * density).toInt()
            CameraUpdateFactory.newLatLngBounds(bounds, edge, (84 * density).toInt(), edge, edge)
        } else {
            CameraUpdateFactory.newLatLngZoom(points.first().toMap(), focus.zoom)
        }
        view.post { if (map === ready) ready.animateCamera(update, 500) }
    }

    AndroidView({ view }, modifier)
}

private fun createMapView(context: Context, interactive: Boolean, density: Float): MapView {
    MapLibre.getInstance(context)
    val margin = (10 * density).toInt()
    val options = MapLibreMapOptions.createFromAttributes(context)
        .textureMode(true)
        .camera(CameraPosition.Builder().target(Netherlands).zoom(6.5).build())
        .compassEnabled(false)
        .logoEnabled(false)
        .attributionEnabled(true)
        .attributionGravity(Gravity.TOP or Gravity.END)
        .attributionMargins(intArrayOf(margin, margin, margin, margin))
    return MapView(context, options).apply {
        if (!interactive) {
            isClickable = false
            isFocusable = false
        }
    }
}

private fun plainStyle(dark: Boolean): String {
    val color = if (dark) "#1E2029" else "#F3EDDD"
    return """{"version":8,"sources":{},"layers":[{"id":"plain","type":"background","paint":{"background-color":"$color"}}]}"""
}

private fun prepare(style: Style, density: Float, routeColor: Int) {
    MarkKind.entries.forEach { style.addImage(it.name, drawMark(it, density)) }
    style.addSource(GeoJsonSource(ROUTE))
    style.addSource(GeoJsonSource(MARKS))
    listOf("casing" to 9f, "line" to 5f).forEach { (name, width) ->
        style.addLayer(
            LineLayer("$ROUTE-$name", ROUTE).withProperties(
                PropertyFactory.lineColor(if (name == "casing") INK else routeColor),
                PropertyFactory.lineWidth(width),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    style.addLayer(
        SymbolLayer("$MARKS-layer", MARKS).withProperties(
            PropertyFactory.iconImage(Expression.get("kind")),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconAnchor(
                Expression.match(
                    Expression.get("kind"),
                    Expression.literal(Property.ICON_ANCHOR_CENTER),
                    Expression.stop(MarkKind.CAR.name, Property.ICON_ANCHOR_BOTTOM),
                ),
            ),
        ),
    )
}

private const val INK = 0xFF14151A.toInt()
private const val YELLOW = 0xFFFFC629.toInt()
private const val BLUE = 0xFF2F8FE0.toInt()
private const val GREEN = 0xFF4CC38A.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

private fun drawMark(kind: MarkKind, density: Float): Bitmap = if (kind == MarkKind.CAR) carPin(density) else dot(kind, density)

private fun dot(kind: MarkKind, density: Float): Bitmap {
    val size = 26f
    val bitmap = Bitmap.createBitmap((size * density).toInt(), (size * density).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val color = when (kind) {
        MarkKind.ME -> BLUE
        MarkKind.START -> GREEN
        else -> YELLOW
    }
    canvas.drawCircle(size / 2, size / 2, 12f, paint(INK))
    canvas.drawCircle(size / 2, size / 2, 10f, paint(WHITE))
    canvas.drawCircle(size / 2, size / 2, 6.5f, paint(color))
    return bitmap
}

private fun carPin(density: Float): Bitmap {
    val bitmap = Bitmap.createBitmap((56 * density).toInt(), (66 * density).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val pin = Path().apply {
        addCircle(28f, 28f, 25f, Path.Direction.CW)
        val tail = Path().apply {
            moveTo(14f, 46f)
            lineTo(28f, 64f)
            lineTo(42f, 46f)
            close()
        }
        op(tail, Path.Op.UNION)
    }
    canvas.drawPath(pin, paint(YELLOW))
    canvas.drawPath(pin, stroke(3f))
    val cabin = Path().apply {
        moveTo(17f, 28f)
        lineTo(20f, 18f)
        quadTo(21f, 16f, 23f, 16f)
        lineTo(33f, 16f)
        quadTo(35f, 16f, 36f, 18f)
        lineTo(39f, 28f)
        close()
    }
    canvas.drawPath(cabin, paint(WHITE))
    canvas.drawPath(cabin, stroke(2f))
    listOf(24.5f, 31.5f).forEach { canvas.drawCircle(it, 23f, 2.2f, paint(INK)) }
    val body = RectF(13f, 27f, 43f, 38f)
    canvas.drawRoundRect(RectF(15f, 35f, 21f, 42f), 2f, 2f, paint(INK))
    canvas.drawRoundRect(RectF(35f, 35f, 41f, 42f), 2f, 2f, paint(INK))
    canvas.drawRoundRect(body, 4f, 4f, paint(BLUE))
    canvas.drawRoundRect(body, 4f, 4f, stroke(2f))
    listOf(18f, 38f).forEach { canvas.drawCircle(it, 32.5f, 2.2f, paint(WHITE)) }
    return bitmap
}

private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

private fun stroke(width: Float) = paint(INK).apply {
    style = Paint.Style.STROKE
    strokeWidth = width
    strokeJoin = Paint.Join.ROUND
}
