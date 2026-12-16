@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.loohp.londontransporteta.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.shared.Shared
import com.slapps.cupertino.toUIColor
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import platform.MapKit.MKAnnotationProtocol
import platform.MapKit.MKAnnotationView
import platform.MapKit.MKFeatureVisibility.MKFeatureVisibilityAdaptive
import platform.MapKit.MKFeatureVisibility.MKFeatureVisibilityHidden
import platform.MapKit.MKMapCamera
import platform.MapKit.MKMapView
import platform.MapKit.MKMapViewDelegateProtocol
import platform.MapKit.MKMarkerAnnotationView
import platform.MapKit.MKOverlayLevelAboveRoads
import platform.MapKit.MKOverlayProtocol
import platform.MapKit.MKOverlayRenderer
import platform.MapKit.MKPointAnnotation
import platform.MapKit.MKPointOfInterestCategoryPublicTransport
import platform.MapKit.MKPointOfInterestFilter
import platform.MapKit.MKPolyline
import platform.MapKit.MKPolylineRenderer
import platform.MapKit.MKStandardMapConfiguration
import platform.MapKit.addOverlays
import platform.MapKit.overlays
import platform.MapKit.removeOverlays
import platform.UIKit.UIColor
import platform.UIKit.UIUserInterfaceStyle.UIUserInterfaceStyleDark
import platform.UIKit.UIUserInterfaceStyle.UIUserInterfaceStyleLight
import platform.darwin.NSObject

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun RailGeoBasemap(
    data: GeoRailMap,
    visibleOperators: Set<String>,
    stations: List<GeoRailStation>,
    pan: RailMapPan?,
    visible: Boolean,
    onStationSelected: (String) -> Unit
) {
    val selectStation = rememberUpdatedState(onStationSelected)
    val delegate = remember { RailStationMapDelegate { selectStation.value(it) } }
    val map = remember {
        MKMapView().apply {
            preferredConfiguration = MKStandardMapConfiguration().apply {
                pointOfInterestFilter = MKPointOfInterestFilter(
                    excludingCategories = listOf(MKPointOfInterestCategoryPublicTransport)
                )
            }
            this.delegate = delegate
            setCamera(railCamera(Coordinates(51.511, -0.124), 85000.0), animated = false)
        }
    }
    val darkMode = Shared.theme.isDarkMode
    LaunchedEffect(map, darkMode) {
        map.overrideUserInterfaceStyle = if (darkMode) UIUserInterfaceStyleDark else UIUserInterfaceStyleLight
    }
    LaunchedEffect(map, data, visibleOperators) {
        map.removeOverlays(map.overlays)
        delegate.styles.clear()
        val overlays = data.segments.flatMap { segment ->
            val operators = segment.operators.filter(visibleOperators::contains)
            val path = segment.points.map { Coordinates(it[0], it[1]) }
            operators.mapIndexed { index, code ->
                memScoped { MKPolyline.polylineWithCoordinates(path.toAppleCoordinates(this), path.size.convert()) }
                    .also { line ->
                        delegate.styles[line] = RailStroke(
                            data.operators.getValue(code).mapColor().toUIColor(),
                            3.0 + 2.5 * (operators.lastIndex - index)
                        )
                    }
            }
        }
        map.addOverlays(overlays, MKOverlayLevelAboveRoads)
    }
    LaunchedEffect(map, stations) {
        map.removeAnnotations(map.annotations.filterIsInstance<RailStationAnnotation>())
        map.addAnnotations(stations.map(::RailStationAnnotation))
    }
    LaunchedEffect(map, pan) {
        if (pan != null) {
            map.setCamera(
                railCamera(Coordinates(pan.station.lat, pan.station.lng), map.camera.centerCoordinateDistance.coerceAtMost(4500.0)),
                animated = true
            )
        }
    }
    DisposableEffect(map) {
        onDispose { map.delegate = null }
    }
    if (visible) {
        UIKitView(
            factory = { map },
            modifier = Modifier.fillMaxSize(),
            properties = UIKitInteropProperties(
                interactionMode = UIKitInteropInteractionMode.NonCooperative,
                isNativeAccessibilityEnabled = true
            )
        )
    }
}

private fun railCamera(center: Coordinates, distance: Double) = MKMapCamera().apply {
    centerCoordinate = center.toAppleCoordinates()
    centerCoordinateDistance = distance
}

private class RailStationAnnotation(val station: GeoRailStation) : MKPointAnnotation() {
    init {
        setCoordinate(Coordinates(station.lat, station.lng).toAppleCoordinates())
        setTitle(station.board.name)
    }
}

private data class RailStroke(val color: UIColor, val width: Double)

private class RailStationMapDelegate(private val onStationSelected: (String) -> Unit) :
    NSObject(), MKMapViewDelegateProtocol {
    val styles = mutableMapOf<MKPolyline, RailStroke>()

    override fun mapView(mapView: MKMapView, rendererForOverlay: MKOverlayProtocol): MKOverlayRenderer {
        val line = rendererForOverlay as? MKPolyline ?: return MKOverlayRenderer(rendererForOverlay)
        return MKPolylineRenderer(line).apply {
            styles[line]?.let { style ->
                strokeColor = style.color
                lineWidth = style.width
            }
        }
    }

    override fun mapView(mapView: MKMapView, viewForAnnotation: MKAnnotationProtocol): MKAnnotationView? {
        val station = viewForAnnotation as? RailStationAnnotation ?: return null
        val reuseIdentifier = "NationalRailStation"
        val marker = mapView.dequeueReusableAnnotationViewWithIdentifier(reuseIdentifier) as? MKMarkerAnnotationView
            ?: MKMarkerAnnotationView(station, reuseIdentifier)
        marker.annotation = station
        marker.markerTintColor = UIColor.darkGrayColor
        marker.titleVisibility = railTitleVisibility(mapView)
        marker.subtitleVisibility = MKFeatureVisibilityHidden
        return marker
    }

    override fun mapView(mapView: MKMapView, regionDidChangeAnimated: Boolean) {
        val visibility = railTitleVisibility(mapView)
        for (annotation in mapView.annotations.filterIsInstance<RailStationAnnotation>()) {
            (mapView.viewForAnnotation(annotation) as? MKMarkerAnnotationView)?.titleVisibility = visibility
        }
    }

    override fun mapView(mapView: MKMapView, didSelectAnnotationView: MKAnnotationView) {
        val station = didSelectAnnotationView.annotation as? RailStationAnnotation ?: return
        mapView.deselectAnnotation(station, animated = false)
        onStationSelected(station.station.board.crs)
    }

    private fun railTitleVisibility(map: MKMapView) =
        if (map.zoom >= 11.5) MKFeatureVisibilityAdaptive else MKFeatureVisibilityHidden
}
