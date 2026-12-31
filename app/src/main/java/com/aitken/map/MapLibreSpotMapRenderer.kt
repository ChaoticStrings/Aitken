package com.aitken.map

import android.graphics.RectF
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aitken.field.SpotNeed
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/**
 * [SpotMapRenderer] on MapLibre Native (OpenGL build) with OpenFreeMap's dark vector style.
 *
 * Why these: MapLibre needs no API key (the repo rule is no keys in source, and Google Maps'
 * SDK reads its key from the manifest at build time); OpenFreeMap serves free vector tiles
 * with no key or request limit. The dark style matches the app's forced dark theme, which
 * protects the rider's night vision. MapLibre keeps a disk cache of tiles it has shown, so
 * roads already viewed still draw without signal.
 *
 * Privacy: tiles are fetched only while this screen is on screen, and a tile request tells
 * the tile server which area is being looked at. Nothing about rides, tags or photos is sent.
 * The recording path never uses this class.
 */
object MapLibreSpotMapRenderer : SpotMapRenderer {

    const val STYLE_URL = "https://tiles.openfreemap.org/styles/dark"

    private const val LOADING_COLOR = 0xFF0E1116.toInt()

    /** Background only: no tiles, no glyphs, nothing fetched. Same colour as the app. */
    private const val OFFLINE_STYLE_JSON =
        """{"version":8,"name":"aitken-offline","sources":{},"layers":[{"id":"bg","type":"background","paint":{"background-color":"#0E1116"}}]}"""

    private const val SRC_CLUSTERS = "aitken-clusters"
    private const val SRC_SPOTS = "aitken-spots"
    private const val SRC_RIDER = "aitken-rider"
    private const val LAYER_CLUSTERS = "aitken-clusters-circle"
    private const val LAYER_SPOTS = "aitken-spots-ring"
    private const val LAYER_SPOT_LABELS = "aitken-spots-label"
    private const val LAYER_RIDER = "aitken-rider-dot"

    /** Same colours as the tag buttons, so a marker reads like the tap that made it. */
    private fun labelColor(label: String) = when (label) {
        "Pothole" -> "#EF5350"
        "Bump" -> "#66BB6A"
        "Speedbreaker" -> "#FFA726"
        else -> "#B0BEC5"
    }

    private class Holder {
        var map: MapLibreMap? = null
        var style: Style? = null
        var latest: MapMarkers? = null
        /** What was last written to the cluster and spot sources; a GPS fix alone skips them. */
        var drawn: MapMarkers? = null
        var fitted = false
        var focused: String? = null
        var bottomInsetPx = 0
        var offline = false
        /** MapLibre's own bottom margins, read once, so lifting never compounds. */
        var baseLogoBottom: Int? = null
        var baseAttributionBottom: Int? = null
    }

    private fun liftOrnaments(h: Holder) {
        val ui = h.map?.uiSettings ?: return
        val logoBottom = h.baseLogoBottom ?: ui.logoMarginBottom.also { h.baseLogoBottom = it }
        val attrBottom = h.baseAttributionBottom ?: ui.attributionMarginBottom.also { h.baseAttributionBottom = it }
        ui.setLogoMargins(ui.logoMarginLeft, ui.logoMarginTop, ui.logoMarginRight, logoBottom + h.bottomInsetPx)
        ui.setAttributionMargins(ui.attributionMarginLeft, ui.attributionMarginTop, ui.attributionMarginRight, attrBottom + h.bottomInsetPx)
    }

    @Composable
    override fun Render(markers: MapMarkers, onTap: (MapTap) -> Unit, onStatus: (MapStatus) -> Unit, modifier: Modifier) {
        val context = LocalContext.current
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val tap by rememberUpdatedState(onTap)
        val holder = remember { Holder() }
        val status by rememberUpdatedState(onStatus)
        val mapView = remember {
            MapLibre.getInstance(context)
            // Dark loading cover instead of MapLibre's default beige, which was all that showed
            // on the owner's phone while the style could not be fetched (31 Dec 2026).
            val options = MapLibreMapOptions.createFromAttributes(context).foregroundLoadColor(LOADING_COLOR)
            MapView(context, options).also { view ->
                // No style means no layers, and the markers live in those layers. If the online
                // style can't be fetched (no signal, or Android blocking the app's network), draw
                // the same markers on a plain dark background rather than show nothing.
                view.addOnDidFailLoadingMapListener {
                    val map = holder.map
                    if (map != null && holder.style == null && !holder.offline) {
                        holder.offline = true
                        status(MapStatus.OFFLINE)
                        map.setStyle(Style.Builder().fromJson(OFFLINE_STYLE_JSON)) { style -> onStyle(holder, style, labels = false) }
                    }
                }
                view.getMapAsync { map ->
                    holder.map = map
                    liftOrnaments(holder)
                    map.uiSettings.setRotateGesturesEnabled(false) // north stays up: easier to read at a glance
                    map.uiSettings.setTiltGesturesEnabled(false)
                    map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                        onStyle(holder, style, labels = true)
                        status(MapStatus.ONLINE)
                    }
                    map.addOnMapClickListener { at ->
                        val p = map.projection.toScreenLocation(at)
                        // 24 px each way: a fingertip, not a pixel, has to hit the marker.
                        val box = RectF(p.x - 24f, p.y - 24f, p.x + 24f, p.y + 24f)
                        val spot = map.queryRenderedFeatures(box, LAYER_SPOTS).firstOrNull()?.getStringProperty("id")
                        val cluster = map.queryRenderedFeatures(box, LAYER_CLUSTERS).firstOrNull()?.getNumberProperty("idx")?.toInt()
                        tap(
                            when {
                                spot != null -> MapTap.Spot(spot)
                                cluster != null -> MapTap.Cluster(cluster)
                                else -> MapTap.Nothing
                            }
                        )
                        true
                    }
                }
            }
        }

        DisposableEffect(lifecycle) {
            // Adding the observer replays ON_CREATE..the current state, so MapView gets its full
            // start-up sequence even though the Activity is already resumed.
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                    Lifecycle.Event.ON_START -> mapView.onStart()
                    Lifecycle.Event.ON_RESUME -> mapView.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    Lifecycle.Event.ON_STOP -> mapView.onStop()
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
                mapView.onDestroy()
            }
        }

        AndroidView(factory = { mapView }, modifier = modifier)

        // The rider moves once a second while recording. Only the rider source follows that;
        // the ~200 clusters and the spots are re-sent only when they themselves change.
        LaunchedEffect(markers) {
            holder.latest = markers
            apply(holder)
        }

        // The map runs under the navigation bar, so lift its required OpenStreetMap attribution
        // and the logo above the bar, where they can still be read and tapped.
        val navBottomPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
        LaunchedEffect(navBottomPx) {
            holder.bottomInsetPx = navBottomPx
            liftOrnaments(holder)
        }
    }

    private fun onStyle(h: Holder, style: Style, labels: Boolean) {
        addLayers(style, labels)
        h.style = style
        h.drawn = null // a new style starts with empty sources
        apply(h)
    }

    private fun addLayers(style: Style, labels: Boolean) {
        style.addSource(GeoJsonSource(SRC_CLUSTERS))
        style.addSource(GeoJsonSource(SRC_SPOTS))
        style.addSource(GeoJsonSource(SRC_RIDER))
        style.addLayer(
            CircleLayer(LAYER_CLUSTERS, SRC_CLUSTERS).withProperties(
                PropertyFactory.circleColor(Expression.get("color")),
                PropertyFactory.circleRadius(Expression.toNumber(Expression.get("r"))),
                PropertyFactory.circleStrokeColor("#0E1116"),
                PropertyFactory.circleStrokeWidth(1f)
            )
        )
        style.addLayer(
            CircleLayer(LAYER_SPOTS, SRC_SPOTS).withProperties(
                PropertyFactory.circleColor(Expression.get("ring")),
                PropertyFactory.circleOpacity(0.18f),
                PropertyFactory.circleRadius(Expression.toNumber(Expression.get("r"))),
                PropertyFactory.circleStrokeColor(Expression.get("ring")),
                PropertyFactory.circleStrokeWidth(3f)
            )
        )
        // Text needs the style's glyph server, which the offline fallback doesn't have.
        if (labels) style.addLayer(
            SymbolLayer(LAYER_SPOT_LABELS, SRC_SPOTS).withProperties(
                PropertyFactory.textField(Expression.get("id")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(12f),
                PropertyFactory.textOffset(arrayOf(0f, 1.8f)),
                PropertyFactory.textColor(Expression.get("ring")),
                PropertyFactory.textHaloColor("#000000"),
                PropertyFactory.textHaloWidth(1.5f)
            )
        )
        style.addLayer(
            CircleLayer(LAYER_RIDER, SRC_RIDER).withProperties(
                PropertyFactory.circleColor("#4FC3F7"),
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2f)
            )
        )
    }

    private fun apply(h: Holder) {
        val style = h.style ?: return
        val map = h.map ?: return
        val m = h.latest ?: return

        style.getSourceAs<GeoJsonSource>(SRC_RIDER)?.setGeoJson(
            FeatureCollection.fromFeatures(listOfNotNull(m.rider?.let {
                Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude))
            }))
        )
        val before = h.drawn
        if (before != null && before.clusters == m.clusters && before.spots == m.spots &&
            before.photoCounts == m.photoCounts && before.focusSpotId == m.focusSpotId
        ) return
        h.drawn = m

        style.getSourceAs<GeoJsonSource>(SRC_CLUSTERS)?.setGeoJson(
            FeatureCollection.fromFeatures(m.clusters.mapIndexed { i, c ->
                Feature.fromGeometry(Point.fromLngLat(c.longitude, c.latitude)).apply {
                    addNumberProperty("idx", i)
                    addStringProperty("color", labelColor(c.label))
                    // 5 px for one tag, growing with how often it was tagged, capped at 10 px.
                    addNumberProperty("r", (4 + c.total).coerceAtMost(10))
                }
            })
        )
        style.getSourceAs<GeoJsonSource>(SRC_SPOTS)?.setGeoJson(
            FeatureCollection.fromFeatures(m.spots.map { s ->
                val photographed = (m.photoCounts[s.id] ?: 0) > 0
                val ring = when {
                    photographed && s.needs == SpotNeed.PHOTO -> "#78909C" // done
                    s.needs.wantsPhoto && !photographed -> "#FFD600"       // stop and photograph
                    else -> "#00E5FF"                                       // ride over it again
                }
                Feature.fromGeometry(Point.fromLngLat(s.longitude, s.latitude)).apply {
                    addStringProperty("id", s.id)
                    addStringProperty("ring", ring)
                    addNumberProperty("r", 18 - 3 * s.priority) // priority 1 → 15 px, 3 → 9 px
                }
            })
        )

        val focus = m.spots.firstOrNull { it.id == m.focusSpotId }
        if (focus != null && h.focused != focus.id) {
            h.focused = focus.id
            h.fitted = true
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(focus.latitude, focus.longitude), 17.0))
        } else if (!h.fitted) {
            val points = m.spots.map { LatLng(it.latitude, it.longitude) }
                .ifEmpty { m.clusters.map { LatLng(it.latitude, it.longitude) } }
            when {
                points.size >= 2 -> {
                    h.fitted = true
                    map.moveCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().includes(points).build(), 80))
                }
                points.size == 1 -> {
                    h.fitted = true
                    map.moveCamera(CameraUpdateFactory.newLatLngZoom(points.single(), 15.0))
                }
            }
        }
    }
}
