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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.shared.Shared
import com.slapps.cupertino.toUIColor
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectIntersectsRect
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSSelectorFromString
import platform.MapKit.MKAnnotationProtocol
import platform.MapKit.MKAnnotationView
import platform.MapKit.MKMapCamera
import platform.MapKit.MKMapView
import platform.MapKit.MKMapViewDelegateProtocol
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
import platform.QuartzCore.CABasicAnimation
import platform.QuartzCore.CAMediaTimingFunction
import platform.QuartzCore.CAShapeLayer
import platform.QuartzCore.kCAMediaTimingFunctionLinear
import platform.UIKit.UIBezierPath
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.UIGestureRecognizerStateBegan
import platform.UIKit.UILabel
import platform.UIKit.UILongPressGestureRecognizer
import platform.UIKit.UIView
import platform.UIKit.UIUserInterfaceStyle.UIUserInterfaceStyleDark
import platform.UIKit.UIUserInterfaceStyle.UIUserInterfaceStyleLight
import platform.UIKit.labelColor
import platform.UIKit.setAccessibilityLabel
import platform.UIKit.setIsAccessibilityElement
import platform.UIKit.systemBackgroundColor
import platform.darwin.NSObject

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun RailGeoBasemap(
    data: GeoRailMap,
    visibleOperators: Set<String>,
    stations: List<GeoRailStation>,
    nearest: GeoRailStation?,
    starting: GeoRailStation?,
    pan: RailMapPan?,
    visible: Boolean,
    onStationSelected: (String) -> Unit,
    onStationLongPressed: (String) -> Unit
) {
    val selectStation = rememberUpdatedState(onStationSelected)
    val longPressStation = rememberUpdatedState(onStationLongPressed)
    val delegate = remember { RailStationMapDelegate({ selectStation.value(it) }, { longPressStation.value(it) }) }
    val map = remember {
        MKMapView().apply {
            preferredConfiguration = MKStandardMapConfiguration().apply {
                pointOfInterestFilter = MKPointOfInterestFilter(
                    excludingCategories = listOf(MKPointOfInterestCategoryPublicTransport)
                )
            }
            this.delegate = delegate
            addGestureRecognizer(UILongPressGestureRecognizer(delegate, NSSelectorFromString("handleLongPress:")))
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
    LaunchedEffect(map, nearest, starting, visible) {
        delegate.updatePulses(map, nearest?.board?.crs.takeIf { visible }, starting?.board?.crs.takeIf { visible })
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

private class RailStationAnnotationView(station: RailStationAnnotation, reuseIdentifier: String) :
    MKAnnotationView(station, reuseIdentifier) {
    private var pulse: CAShapeLayer? = null
    private var pulseColor: Color? = null
    private val marker = UIView(frame = CGRectMake(6.0, 6.0, 12.0, 12.0)).apply {
        backgroundColor = UIColor.whiteColor
        layer.cornerRadius = 6.0
        layer.borderWidth = 2.0
        layer.borderColor = UIColor.colorWithRed(40.0 / 255, 49.0 / 255, 60.0 / 255, 1.0).CGColor
        userInteractionEnabled = false
    }
    val label = UILabel().apply {
        font = UIFont.systemFontOfSize(12.0)
        textColor = UIColor.labelColor
        backgroundColor = UIColor.systemBackgroundColor.colorWithAlphaComponent(0.85)
        hidden = true
        userInteractionEnabled = false
    }

    init {
        setFrame(CGRectMake(0.0, 0.0, 24.0, 24.0))
        clipsToBounds = false
        setIsAccessibilityElement(true)
        addSubview(marker)
        addSubview(label)
    }

    fun bind(station: RailStationAnnotation) {
        annotation = station
        setAccessibilityLabel(station.station.board.name)
        label.text = station.station.board.name
        label.sizeToFit()
        label.setFrame(label.frame.useContents { CGRectMake(22.0, 12.0 - size.height / 2, size.width, size.height) })
        label.hidden = true
    }

    fun showPulse(color: Color?) {
        if (pulseColor == color) return
        pulseColor = color
        pulse?.removeFromSuperlayer()
        pulse = null
        if (color == null) return
        val radius = (RAIL_PULSE_MIN_RADIUS + RAIL_PULSE_MAX_RADIUS) / 2.0
        val diameter = radius * 2
        pulse = CAShapeLayer().apply {
            frame = CGRectMake(12.0 - radius, 12.0 - radius, diameter, diameter)
            path = UIBezierPath.bezierPathWithOvalInRect(CGRectMake(0.0, 0.0, diameter, diameter)).CGPath
            fillColor = color.copy(alpha = RAIL_PULSE_FILL_ALPHA).toUIColor().CGColor
            strokeColor = color.toUIColor().CGColor
            lineWidth = RAIL_PULSE_STROKE.toDouble()
            this@RailStationAnnotationView.layer.insertSublayer(this, atIndex = 0U)
            addAnimation(CABasicAnimation.animationWithKeyPath("transform.scale").apply {
                fromValue = RAIL_PULSE_MIN_RADIUS / radius
                toValue = RAIL_PULSE_MAX_RADIUS / radius
                duration = RAIL_PULSE_DURATION_MS / 1000.0
                timingFunction = CAMediaTimingFunction.functionWithName(kCAMediaTimingFunctionLinear)
                autoreverses = true
                repeatCount = Float.POSITIVE_INFINITY
            }, forKey = "railStationPulse")
        }
    }

    fun markerBounds(map: MKMapView) = convertRect(marker.frame, toView = map)

    fun labelBounds(map: MKMapView) = convertRect(label.frame, toView = map)
}


private data class RailStroke(val color: UIColor, val width: Double)

@OptIn(kotlinx.cinterop.BetaInteropApi::class)
private class RailStationMapDelegate(
    private val onStationSelected: (String) -> Unit,
    private val onStationLongPressed: (String) -> Unit
) : NSObject(), MKMapViewDelegateProtocol {
    val styles = mutableMapOf<MKPolyline, RailStroke>()
    private var nearestStation: String? = null

    private var startingStation: String? = null

    private fun pulseColor(crs: String): Color? = when (crs) {
        startingStation -> startingRailStationColor
        nearestStation -> nearestRailStationColor
        else -> null
    }

    fun updatePulses(map: MKMapView, nearest: String?, starting: String?) {
        val changed = setOfNotNull(nearestStation, startingStation, nearest, starting)
        nearestStation = nearest
        startingStation = starting
        for (annotation in map.annotations.filterIsInstance<RailStationAnnotation>()) {
            val crs = annotation.station.board.crs
            if (crs in changed) {
                (map.viewForAnnotation(annotation) as? RailStationAnnotationView)?.showPulse(pulseColor(crs))
            }
        }
    }

    @ObjCAction
    fun handleLongPress(gesture: UILongPressGestureRecognizer) {
        if (gesture.state != UIGestureRecognizerStateBegan) return
        val map = gesture.view as? MKMapView ?: return
        val (touchX, touchY) = gesture.locationInView(map).useContents { x to y }
        var closestDistance = 24.0 * 24.0
        var closest: RailStationAnnotation? = null
        for (annotation in map.annotations.filterIsInstance<RailStationAnnotation>()) {
            val marker = map.viewForAnnotation(annotation) as? RailStationAnnotationView ?: continue
            val distance = marker.markerBounds(map).useContents {
                val dx = origin.x + size.width / 2 - touchX
                val dy = origin.y + size.height / 2 - touchY
                dx * dx + dy * dy
            }
            if (distance < closestDistance) {
                closestDistance = distance
                closest = annotation
            }
        }
        closest?.let { onStationLongPressed(it.station.board.crs) }
    }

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
        val marker = mapView.dequeueReusableAnnotationViewWithIdentifier(reuseIdentifier) as? RailStationAnnotationView
            ?: RailStationAnnotationView(station, reuseIdentifier)
        marker.bind(station)
        marker.showPulse(pulseColor(station.station.board.crs))
        return marker
    }

    override fun mapView(mapView: MKMapView, didAddAnnotationViews: List<*>) {
        updateStationLabels(mapView)
    }

    override fun mapView(mapView: MKMapView, regionDidChangeAnimated: Boolean) {
        updateStationLabels(mapView)
    }

    private fun updateStationLabels(map: MKMapView) {
        val markers = map.annotations.filterIsInstance<RailStationAnnotation>()
            .mapNotNull { map.viewForAnnotation(it) as? RailStationAnnotationView }
        if (map.zoom < 11.5) {
            markers.forEach { it.label.hidden = true }
            return
        }
        val occupied = markers.mapTo(mutableListOf<CValue<CGRect>>()) { it.markerBounds(map) }
        for (marker in markers) {
            val bounds = marker.labelBounds(map)
            val visible = CGRectIntersectsRect(map.bounds, bounds) && occupied.none { CGRectIntersectsRect(it, bounds) }
            marker.label.hidden = !visible
            if (visible) occupied.add(bounds)
        }
    }

    override fun mapView(mapView: MKMapView, didSelectAnnotationView: MKAnnotationView) {
        val station = didSelectAnnotationView.annotation as? RailStationAnnotation ?: return
        mapView.deselectAnnotation(station, animated = false)
        onStationSelected(station.station.board.crs)
    }
}
