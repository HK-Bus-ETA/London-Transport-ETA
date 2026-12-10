/*
 * This file is part of LondonTransportETA.
 *
 * Copyright (C) 2026. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2026. Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.loohp.londontransporteta.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.zIndex
import co.touchlab.stately.concurrency.Lock
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.isTrain
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.shared.LondonBusStopClosure
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.radians
import com.loohp.londontransporteta.common.utils.withLock
import com.loohp.londontransporteta.compose.LocationOff
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.PlatformFilledTonalIconToggleButton
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.utils.ProjectedRoutePoint
import com.loohp.londontransporteta.utils.ProjectedScreenBounds
import com.loohp.londontransporteta.utils.ProjectedScreenPoint
import com.loohp.londontransporteta.utils.RouteDirectionArrow
import com.loohp.londontransporteta.utils.calculateRouteDirectionArrows
import com.loohp.londontransporteta.utils.checkLocationPermission
import com.loohp.londontransporteta.utils.mapRouteColor
import com.loohp.londontransporteta.utils.getOperatorColor
import com.loohp.londontransporteta.utils.pathsInRouteDirection
import com.loohp.londontransporteta.utils.resize
import com.slapps.cupertino.toUIColor
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CValue
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.NativePlacement
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.free
import kotlinx.cinterop.get
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.useContents
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import opensavvy.pedestal.weak.ExperimentalWeakApi
import opensavvy.pedestal.weak.WeakMap
import platform.CoreGraphics.CGAffineTransformMakeRotation
import platform.CoreGraphics.CGPoint
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.CoreLocation.CLLocationCoordinate2D
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.CoreLocation.CLLocationDistance
import platform.MapKit.MKAnnotationProtocol
import platform.MapKit.MKAnnotationView
import platform.MapKit.MKMapCamera
import platform.MapKit.MKMapView
import platform.MapKit.MKMapViewDelegateProtocol
import platform.MapKit.MKOverlayLevelAboveRoads
import platform.MapKit.MKOverlayProtocol
import platform.MapKit.MKOverlayRenderer
import platform.MapKit.MKPolygon
import platform.MapKit.MKPolygonRenderer
import platform.MapKit.MKPointAnnotation
import platform.MapKit.MKPolyline
import platform.MapKit.MKPolylineRenderer
import platform.MapKit.addOverlays
import platform.MapKit.overlays
import platform.MapKit.removeOverlays
import platform.Foundation.NSAttributedString
import platform.Foundation.NSMutableAttributedString
import platform.Foundation.appendAttributedString
import platform.Foundation.create
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSStrikethroughStyleAttributeName
import platform.UIKit.NSTextAlignmentCenter
import platform.UIKit.UIBezierPath
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.UIImage
import platform.UIKit.UILabel
import platform.UIKit.UIUserInterfaceStyle.UIUserInterfaceStyleDark
import platform.UIKit.UIUserInterfaceStyle.UIUserInterfaceStyleLight
import platform.UIKit.UIView
import platform.QuartzCore.CAShapeLayer
import platform.QuartzCore.CATransaction
import platform.QuartzCore.kCALineJoinRound
import platform.darwin.NSObject
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class, ExperimentalWeakApi::class)
@Composable
actual fun MapRouteInterface(
    instance: AppActiveContext,
    sections: ImmutableList<MapRouteSection>,
    selectedStopState: MutableIntState,
    selectedSectionState: MutableIntState,
    useSizeToggle: Boolean,
    sizeToggleState: MutableState<Boolean>,
    busMarkers: List<BusMapMarker>
) {
    var selectedSection by selectedSectionState
    var selectedStop by selectedStopState
    val indexMap by remember(sections) { derivedStateOf { sections.map { s -> s.waypoints.buildStopListMapping(instance, s.stops) } } }
    val darkMode = Shared.theme.isDarkMode
    val pathColors = remember(sections, darkMode) { sections.map { it.waypoints.mapRouteColor(darkMode) } }
    val closures = rememberMapBusStopClosures(sections)
    val useMetropolitanFont by Shared.useMetropolitanFont.collectAsStateMultiplatform()
    val iconNames = remember(sections) {
        sections.map { if (it.waypoints.co.isTrain) "rail_stop" else "bus_tfl" }
    }
    val shouldShowStopIndex = remember { sections.map { s -> !s.waypoints.co.isTrain } }
    val anchors = remember { sections.map { s -> if (s.waypoints.co.isTrain) Offset(0.5F, 0.5F) else Offset(0.5F, 1.0F) } }
    val polylineSectionIndexMap = remember { WeakMap<MKPolyline, Int>() }
    val mapDelegate = remember(indexMap, sections) { MapDelegate(iconNames, pathColors.toMutableList(), anchors, polylineSectionIndexMap, sections) { sectionIndex, stopIndex ->
        selectedSection = sectionIndex
        selectedStop = indexMap[sectionIndex][stopIndex] + 1
    } }
    val map = remember { MKMapView() }
    val busAnnotations = remember(map) { mutableMapOf<String, BusPositionAnnotation>() }
    LaunchedEffect(map, busMarkers, useMetropolitanFont) {
        val visibleIds = busMarkers.mapTo(mutableSetOf()) { it.id }
        for (id in busAnnotations.keys.toList()) {
            if (id !in visibleIds) busAnnotations.remove(id)?.let { map.removeAnnotation(it) }
        }
        coroutineScope {
            for (bus in busMarkers) {
                val annotation = busAnnotations.getOrPut(bus.id) {
                    BusPositionAnnotation(bus, useMetropolitanFont).also { map.addAnnotation(it) }
                }
                annotation.bus = bus
                annotation.useMetropolitanFont = useMetropolitanFont
                (map.viewForAnnotation(annotation) as? BusPositionAnnotationView)?.update(bus, map.camera.heading)
                launch { animateBusMarker(annotation.location, bus.location, annotation::move) }
                launch {
                    animateBusBearing(annotation.displayedBearing, bus.bearing) { bearing ->
                        annotation.displayedBearing = bearing
                        (map.viewForAnnotation(annotation) as? BusPositionAnnotationView)?.updateHeading(map.camera.heading)
                    }
                }
            }
        }
    }
    val lock = remember { Lock() }
    LaunchedEffect(map, darkMode) {
        map.overrideUserInterfaceStyle = if (darkMode) UIUserInterfaceStyleDark else UIUserInterfaceStyleLight
    }

    var camera by remember { mutableStateOf(MKMapCamera()) }

    var init by remember { mutableStateOf(false) }
    var hasLocation by remember { mutableStateOf(false) }
    var gpsEnabled by remember { mutableStateOf(false) }

    var annotations: List<MKAnnotationProtocol> by remember { mutableStateOf(emptyList()) }
    var overlays: List<MKPolyline> by remember { mutableStateOf(emptyList()) }

    LaunchedEffect (selectedSection, selectedStop) {
        CoroutineScope(Dispatchers.Main).launch {
            delay(200.milliseconds)
            lock.withLock {
                if (init) {
                    val location = sections[selectedSection].stops[selectedStop - 1].stop.location
                    camera = MKMapCamera()
                    camera.centerCoordinate = location.toAppleCoordinates()
                    camera.altitude = DefaultAltitude
                    map.setCamera(camera, true)

                    val index = indexMap[selectedSection].indexOf(selectedStop - 1)
                    if (index >= 0) {
                        annotations.filterIsInstance<MapAnnotation>().firstOrNull {
                            it.sectionIndex() == selectedSection && it.index() == index
                        }?.let { map.selectAnnotation(it, true) }
                    }
                } else {
                    init = true
                }
            }
        }
    }
    LaunchedEffect (gpsEnabled) {
        CoroutineScope(Dispatchers.Main).launch {
            lock.withLock {
                map.showsUserLocation = gpsEnabled
            }
        }
    }
    LaunchedEffect(sections, closures, useMetropolitanFont) {
        lock.withLock {
            val selected = map.selectedAnnotations.filterIsInstance<MapAnnotation>().firstOrNull()
            map.removeAnnotations(annotations)
            annotations = sections.flatMapIndexed { sectionIndex, section ->
                section.waypoints.stops.mapIndexedNotNull { index, stop ->
                    val stopIndex = indexMap[sectionIndex].getOrNull(index) ?: return@mapIndexedNotNull null
                    val closure = closures[sectionIndex][index]
                    MapAnnotation(
                        stopName = stop.name[Shared.language],
                        remark = stop.remark?.get(Shared.language),
                        positionPrefix = if (shouldShowStopIndex[sectionIndex]) "${stopIndex + 1}. " else "",
                        sectionIndex = sectionIndex,
                        index = index,
                        location = stop.location,
                        closure = closure,
                        useMetropolitanFont = useMetropolitanFont
                    )
                }
            }
            map.addAnnotations(annotations)
            if (selected != null) {
                annotations.filterIsInstance<MapAnnotation>().firstOrNull {
                    it.sectionIndex() == selected.sectionIndex() && it.index() == selected.index()
                }?.let { map.selectAnnotation(it, false) }
            }
        }
    }
    DisposableEffect(sections) {
        val allocated = mutableListOf<CPointer<*>>()
        CoroutineScope(Dispatchers.Main).launch {
            lock.withLock {
                map.removeOverlays(overlays)
                overlays = sections.flatMapIndexed { sectionIndex, section ->
                    section.waypoints.paths.map { path ->
                        MKPolyline.polylineWithCoordinates(path.toAppleCoordinates(nativeHeap).apply { allocated.add(this) }, path.size.convert())
                            .also { polylineSectionIndexMap[it] = sectionIndex }
                    }
                }
                map.addOverlays(overlays, MKOverlayLevelAboveRoads)
            }
        }
        onDispose { allocated.forEach { nativeHeap.free(it) } }
    }
    LaunchedEffect (mapDelegate) {
        CoroutineScope(Dispatchers.Main).launch {
            lock.withLock {
                map.delegate = mapDelegate
                map.removeOverlays(overlays)
                map.addOverlays(overlays, MKOverlayLevelAboveRoads)
            }
            delay(250.milliseconds)
            lock.withLock { mapDelegate.updateDirectionArrows(map) }
        }
    }
    LaunchedEffect (pathColors) {
        CoroutineScope(Dispatchers.Main).launch {
            lock.withLock {
                for ((index, pathColor) in pathColors.withIndex()) {
                    mapDelegate.update(index, pathColor)
                }
            }
        }
    }
    LaunchedEffect (Unit) {
        CoroutineScope(Dispatchers.Main).launch {
            lock.withLock {
                val location = sections[selectedSection].stops[selectedStop - 1].stop.location
                camera.centerCoordinate = location.toAppleCoordinates()
                camera.altitude = DefaultAltitude
                map.setCamera(camera, false)
                checkLocationPermission(instance, true) { hasLocation = it }
            }
        }
    }

    Box {
        if (hasLocation && !gpsEnabled) {
            FilledTonalIconToggleButton(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(100F)
                    .padding(1.dp),
                checked = gpsEnabled,
                onCheckedChange = { gpsEnabled = !gpsEnabled }
            ) {
                Icon(
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center),
                    painter = PlatformIcons.Outlined.LocationOff,
                    contentDescription = "Enable GPS"
                )
            }
        }
        UIKitView(
            factory = {
                @Suppress("USELESS_CAST")
                map as UIView
            },
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent { if (init) drawContent() },
            properties = UIKitInteropProperties(
                interactionMode = UIKitInteropInteractionMode.NonCooperative,
                isNativeAccessibilityEnabled = true
            )
        )
    }
}

@OptIn(ExperimentalForeignApi::class, ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalWeakApi::class)
@Composable
actual fun MapSelectInterface(
    instance: AppActiveContext,
    initialPosition: Coordinates,
    currentRadius: Float,
    busStops: List<NearbyBusStopMarker>,
    onMove: (Coordinates, Float) -> Unit
) {
    val map = remember { MKMapView() }
    val lock = remember { Lock() }
    val camera = remember { MKMapCamera() }
    var hasLocation by remember { mutableStateOf(false) }
    var gpsEnabled by remember { mutableStateOf(false) }
    var lastLocation by remember { mutableStateOf(initialPosition) }
    var lastZoom by remember { mutableFloatStateOf(0F) }
    var init by remember { mutableStateOf(false) }
    val busStopAnnotations = remember { mutableMapOf<NearbyBusStopMarker, NearbyBusStopAnnotation>() }
    val busStopDelegate = remember {
        object : NSObject(), MKMapViewDelegateProtocol {
            override fun mapView(mapView: MKMapView, viewForAnnotation: MKAnnotationProtocol): MKAnnotationView? {
                val stop = viewForAnnotation as? NearbyBusStopAnnotation ?: return null
                return MKAnnotationView(stop, "NearbyBusStop").apply {
                    setFrame(CGRectMake(0.0, 0.0, 20.0, 20.0))
                    backgroundColor = Color(NEARBY_BUS_STOP_RED).toUIColor()
                    layer.cornerRadius = 10.0
                    layer.borderWidth = 1.0
                    layer.borderColor = UIColor.whiteColor.CGColor
                    userInteractionEnabled = false
                    if (stop.marker.letter.isEmpty()) {
                        addSubview(UIView(frame = CGRectMake(5.0, 5.0, 10.0, 10.0)).apply {
                            layer.cornerRadius = 5.0
                            layer.borderWidth = 1.5
                            layer.borderColor = UIColor.whiteColor.CGColor
                        })
                        addSubview(UIView(frame = CGRectMake(4.0, 9.0, 12.0, 2.0)).apply {
                            backgroundColor = UIColor.whiteColor
                        })
                    } else {
                        addSubview(UILabel(frame = CGRectMake(1.0, 0.0, 18.0, 20.0)).apply {
                            text = stop.marker.letter
                            textColor = UIColor.whiteColor
                            textAlignment = NSTextAlignmentCenter
                            font = UIFont.boldSystemFontOfSize(10.0)
                            adjustsFontSizeToFitWidth = true
                        })
                    }
                }
            }
        }
    }
    DisposableEffect(map, busStopDelegate) {
        map.delegate = busStopDelegate
        onDispose { map.delegate = null }
    }
    LaunchedEffect(busStops) {
        val stops = busStops.toSet()
        val obsolete = busStopAnnotations.keys.filterNot(stops::contains)
        map.removeAnnotations(obsolete.mapNotNull(busStopAnnotations::remove))
        val newStops = stops.filterNot(busStopAnnotations::containsKey)
        map.addAnnotations(newStops.map { stop ->
            NearbyBusStopAnnotation(stop).also { busStopAnnotations[stop] = it }
        })
    }

    LaunchedEffect (gpsEnabled) {
        CoroutineScope(Dispatchers.Main).launch {
            lock.withLock {
                map.showsUserLocation = gpsEnabled
            }
        }
    }
    LaunchedEffect (Unit) {
        CoroutineScope(Dispatchers.Main).launch {
            delay(200.milliseconds)
            lock.withLock {
                camera.centerCoordinate = initialPosition.toAppleCoordinates()
                camera.altitude = DefaultAltitude
                map.setCamera(camera, false)
                checkLocationPermission(instance, true) { hasLocation = it }
                init = true
            }
        }
    }
    LaunchedEffect (initialPosition) {
        CoroutineScope(Dispatchers.Main).launch {
            lock.withLock {
                if (init) {
                    camera.centerCoordinate = initialPosition.toAppleCoordinates()
                    camera.altitude = DefaultAltitude
                    map.setCamera(camera, true)
                }
            }
        }
    }
    LaunchedEffect (Unit) {
        CoroutineScope(Dispatchers.Main).launch {
            while (true) {
                if (init) {
                    val newLocation = map.centerCoordinate.useContents { Coordinates(latitude, longitude) }
                    val newZoom = map.zoom.toFloat()
                    if (lastLocation != newLocation || lastZoom != newZoom) {
                        onMove.invoke(newLocation, newZoom)
                        lastLocation = newLocation
                        lastZoom = newZoom
                    }
                }
                delay(250.milliseconds)
            }
        }
    }

    Box {
        if (hasLocation && !gpsEnabled) {
            PlatformFilledTonalIconToggleButton(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(100F)
                    .padding(1.dp)
                    .plainTooltip("Enable GPS"),
                checked = gpsEnabled,
                onCheckedChange = { gpsEnabled = !gpsEnabled }
            ) {
                Icon(
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center),
                    painter = PlatformIcons.Outlined.LocationOff,
                    contentDescription = "Enable GPS"
                )
            }
        }
        UIKitView(
            factory = {
                @Suppress("USELESS_CAST")
                map as UIView
            },
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent { if (init) drawContent() },
            properties = UIKitInteropProperties(
                interactionMode = UIKitInteropInteractionMode.NonCooperative,
                isNativeAccessibilityEnabled = true
            )
        )
    }
}

@OptIn(ExperimentalForeignApi::class)
private class NearbyBusStopAnnotation(val marker: NearbyBusStopMarker) : MKPointAnnotation() {
    init { setCoordinate(marker.location.toAppleCoordinates()) }
}

private fun routeMapFont(size: Double, useMetropolitanFont: Boolean, bold: Boolean = false): UIFont {
    if (useMetropolitanFont) {
        UIFont.fontWithName("MetropolitanLine-Regular", size)?.let { return it }
    }
    return if (bold) UIFont.boldSystemFontOfSize(size) else UIFont.systemFontOfSize(size)
}

const val DefaultAltitude: CLLocationDistance = 2500.0

@OptIn(ExperimentalForeignApi::class)
inline fun Offset.asAppleMapOffset(image: UIImage): CValue<CGPoint> {
    val (width, height) = image.size.useContents { width to height }
    return CGPointMake((width * 0.5) - (width * x), (height * 0.5) - (height * y))
}

@OptIn(ExperimentalForeignApi::class)
private class BusPositionAnnotation(var bus: BusMapMarker, var useMetropolitanFont: Boolean) : MKPointAnnotation() {
    var displayedBearing = bus.bearing
    var location: Coordinates = bus.location
        private set

    init {
        setTitle(bus.registration)
        setCoordinate(location.toAppleCoordinates())
    }

    fun move(position: Coordinates) {
        location = position
        setCoordinate(position.toAppleCoordinates())
    }
}

@OptIn(ExperimentalForeignApi::class)
private class BusPositionAnnotationView(annotation: BusPositionAnnotation, cameraHeading: Double) : MKAnnotationView(annotation, "BusPosition") {
    private val badge = UILabel(frame = CGRectMake(8.0, 8.0, 32.0, 32.0))
    private val arrow = CAShapeLayer().apply {
        frame = CGRectMake(0.0, 0.0, 48.0, 48.0)
        path = UIBezierPath().apply {
            moveToPoint(CGPointMake(24.0, 1.5))
            addLineToPoint(CGPointMake(29.0, 8.5))
            addLineToPoint(CGPointMake(19.0, 8.5))
            closePath()
        }.CGPath
        strokeColor = UIColor.whiteColor.CGColor
        lineWidth = 1.4
        lineJoin = kCALineJoinRound
    }
    private val details = UILabel()

    init {
        setFrame(CGRectMake(0.0, 0.0, 48.0, 48.0))
        layer.zPosition = 4.0
        layer.addSublayer(arrow)
        canShowCallout = true
        badge.layer.cornerRadius = 16.0
        badge.layer.borderColor = UIColor.whiteColor.CGColor
        badge.layer.borderWidth = 2.0
        badge.clipsToBounds = true
        badge.textColor = UIColor.whiteColor
        badge.textAlignment = NSTextAlignmentCenter
        addSubview(badge)
        details.numberOfLines = 0
        details.preferredMaxLayoutWidth = 240.0
        detailCalloutAccessoryView = details
        update(annotation.bus, cameraHeading)
    }

    @OptIn(BetaInteropApi::class)
    fun update(bus: BusMapMarker, cameraHeading: Double) {
        val annotation = annotation as? BusPositionAnnotation ?: return
        val useCustomFont = annotation.useMetropolitanFont
        annotation.setTitle(if (useCustomFont) "" else bus.registration)
        badge.text = bus.routeNumber
        badge.font = routeMapFont(if (bus.routeNumber.length > 3) 9.0 else 12.0, useCustomFont, bold = true)
        details.font = routeMapFont(12.0, useCustomFont)
        val color = Color(if (bus.stale) STALE_BUS_MARKER_COLOR else LIVE_BUS_MARKER_COLOR).toUIColor()
        badge.backgroundColor = color
        arrow.fillColor = color.CGColor
        updateHeading(cameraHeading)
        if (useCustomFont) {
            val text = NSMutableAttributedString.create(
                string = bus.registration + "\n",
                attributes = mapOf(NSFontAttributeName to routeMapFont(14.0, true, bold = true)),
            )
            text.appendAttributedString(NSAttributedString.create(
                string = bus.popupText,
                attributes = mapOf(NSFontAttributeName to routeMapFont(12.0, true)),
            ))
            details.attributedText = text
        } else {
            details.text = bus.popupText
        }
    }

    fun updateHeading(cameraHeading: Double) {
        val bearing = (annotation as? BusPositionAnnotation)?.displayedBearing
        arrow.hidden = bearing == null
        if (bearing != null) {
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            arrow.setAffineTransform(CGAffineTransformMakeRotation((bearing - cameraHeading) * PI / 180))
            CATransaction.commit()
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
class MapDelegate(
    private val iconName: List<String>,
    private val color: MutableList<Color>,
    private val anchor: List<Offset>,
    private val polylineSectionIndexMap: WeakMap<MKPolyline, Int>,
    private val sections: ImmutableList<MapRouteSection>,
    private val callback: (Int, Int) -> Unit,
): NSObject(), MKMapViewDelegateProtocol {

    private val polylineRenderers = List(iconName.size) { mutableSetOf<MKPolylineRenderer>() }
    private val directionArrowRenderers = List(iconName.size) { mutableSetOf<MKPolygonRenderer>() }
    private val directionArrowSectionIndexMap = mutableMapOf<MKPolygon, Int>()
    private var directionArrowOverlays: List<MKPolygon> = emptyList()

    fun update(sectionIndex: Int, color: Color = this.color[sectionIndex]) {
        this.color[sectionIndex] = color
        for (renderer in polylineRenderers[sectionIndex]) {
            renderer.strokeColor = color.toUIColor()
            renderer.lineWidth = 5.0
            renderer.setNeedsDisplay()
        }
        for (renderer in directionArrowRenderers[sectionIndex]) {
            renderer.fillColor = color.toUIColor()
            renderer.strokeColor = color.toUIColor()
            renderer.setNeedsDisplay()
        }
    }

    override fun mapView(mapView: MKMapView, viewForAnnotation: MKAnnotationProtocol): MKAnnotationView? {
        if (viewForAnnotation is BusPositionAnnotation) return BusPositionAnnotationView(viewForAnnotation, mapView.camera.heading)
        if (viewForAnnotation is MapAnnotation) {
            val identifier = "StopMarker"
            val sectionIndex = viewForAnnotation.sectionIndex()
            val annotationView: MKAnnotationView
            val dequeuedAnnotationView = mapView.dequeueReusableAnnotationViewWithIdentifier(identifier)
            if (dequeuedAnnotationView == null) {
                annotationView = MKAnnotationView(viewForAnnotation, identifier)
            } else {
                annotationView = dequeuedAnnotationView
                annotationView.annotation = viewForAnnotation
            }
            annotationView.detailCalloutAccessoryView = viewForAnnotation.stopCallout()
            annotationView.canShowCallout = true
            annotationView.layer.zPosition = 1.0
            UIImage.imageNamed(if (viewForAnnotation.closure != null) "bus_tfl_closed" else iconName[sectionIndex])?.resize(36.0)?.apply {
                annotationView.image = this
                annotationView.centerOffset = anchor[sectionIndex].asAppleMapOffset(this)
            }
            return annotationView
        }
        return null
    }

    private var lastCameraHeading: Double? = null

    override fun mapViewDidChangeVisibleRegion(mapView: MKMapView) {
        val heading = mapView.camera.heading
        if (heading == lastCameraHeading) return
        lastCameraHeading = heading
        for (annotation in mapView.annotations.filterIsInstance<BusPositionAnnotation>()) {
            (mapView.viewForAnnotation(annotation) as? BusPositionAnnotationView)?.updateHeading(heading)
        }
    }

    override fun mapView(mapView: MKMapView, regionDidChangeAnimated: Boolean) {
        updateDirectionArrows(mapView)
    }

    fun updateDirectionArrows(mapView: MKMapView) {
        val (width, height) = mapView.frame.useContents { size.width to size.height }
        if (width <= 0.0 || height <= 0.0) return

        val occupied = mutableListOf<ProjectedScreenPoint>()
        val allStops = sections.flatMap { section ->
            section.waypoints.stops.map { stop ->
                mapView.convertCoordinate(stop.location.toAppleCoordinates(), toPointToView = mapView).useContents {
                    ProjectedScreenPoint(x, y)
                }
            }
        }
        val bounds = ProjectedScreenBounds(0.0, 0.0, width, height)
        directionArrowSectionIndexMap.clear()
        val newOverlays = mutableListOf<MKPolygon>()
        for ((sectionIndex, section) in sections.withIndex()) {
            val paths = section.waypoints.pathsInRouteDirection().map { path ->
                path.map { location ->
                    mapView.convertCoordinate(location.toAppleCoordinates(), toPointToView = mapView).useContents {
                        ProjectedRoutePoint(location, x, y)
                    }
                }
            }
            val arrows = calculateRouteDirectionArrows(
                paths = paths,
                stops = allStops,
                bounds = bounds,
                occupiedArrowPoints = occupied
            )
            occupied += arrows.map { ProjectedScreenPoint(it.x, it.y) }
            newOverlays += arrows.map { arrow ->
                createDirectionArrowOverlay(mapView, arrow).also {
                    directionArrowSectionIndexMap[it] = sectionIndex
                }
            }
        }
        directionArrowRenderers.forEach { it.clear() }
        mapView.removeOverlays(mapView.overlays.filterIsInstance<MKPolygon>())
        directionArrowOverlays = newOverlays
        mapView.addOverlays(directionArrowOverlays, MKOverlayLevelAboveRoads)
    }

    private fun createDirectionArrowOverlay(mapView: MKMapView, arrow: RouteDirectionArrow): MKPolygon {
        val angle = arrow.rotation.toDouble().radians
        val cosine = cos(angle)
        val sine = sin(angle)
        val relativePoints = listOf(
            0.0 to -8.0,
            7.2 to 8.0,
            0.0 to 4.4,
            -7.2 to 8.0
        )
        val coordinates = nativeHeap.allocArray<CLLocationCoordinate2D>(relativePoints.size)
        try {
            relativePoints.forEachIndexed { index, (relativeX, relativeY) ->
                val point = CGPointMake(
                    arrow.x + relativeX * cosine - relativeY * sine,
                    arrow.y + relativeX * sine + relativeY * cosine
                )
                mapView.convertPoint(point, toCoordinateFromView = mapView).useContents {
                    coordinates[index].latitude = latitude
                    coordinates[index].longitude = longitude
                }
            }
            return MKPolygon.polygonWithCoordinates(coordinates, relativePoints.size.convert())
        } finally {
            nativeHeap.free(coordinates)
        }
    }

    override fun mapView(mapView: MKMapView, didSelectAnnotationView: MKAnnotationView) {
        val annotation = (didSelectAnnotationView.annotation as? MapAnnotation)?: return
        callback.invoke(annotation.sectionIndex(), annotation.index())
    }

    override fun mapView(mapView: MKMapView, rendererForOverlay: MKOverlayProtocol): MKOverlayRenderer {
        val polyline = rendererForOverlay as? MKPolyline
        if (polyline != null) {
            val sectionIndex = polylineSectionIndexMap[polyline]
            if (sectionIndex != null) {
                val renderer = MKPolylineRenderer(polyline)
                renderer.strokeColor = color[sectionIndex].toUIColor()
                renderer.lineWidth = 5.0
                renderer.setNeedsDisplay()
                polylineRenderers[sectionIndex].add(renderer)
                return renderer
            }
        }
        val polygon = rendererForOverlay as? MKPolygon
        if (polygon != null) {
            val sectionIndex = directionArrowSectionIndexMap[polygon]
            if (sectionIndex != null) {
                val renderer = MKPolygonRenderer(polygon)
                renderer.fillColor = color[sectionIndex].toUIColor()
                renderer.strokeColor = color[sectionIndex].toUIColor()
                renderer.lineWidth = 1.0
                renderer.setNeedsDisplay()
                directionArrowRenderers[sectionIndex].add(renderer)
                return renderer
            }
        }
        return MKOverlayRenderer(rendererForOverlay)
    }

}

@ExperimentalForeignApi
class MapAnnotation(
    private val stopName: String,
    private val remark: String?,
    private val positionPrefix: String,
    private val sectionIndex: Int,
    private val index: Int,
    private val location: Coordinates,
    val closure: LondonBusStopClosure?,
    private val useMetropolitanFont: Boolean
): NSObject(), MKAnnotationProtocol {

    private val appleCoordinates = location.toAppleCoordinates()

    @OptIn(BetaInteropApi::class)
    fun stopCallout(): UILabel? {
        val status = closure
        if (status == null && !useMetropolitanFont) return null
        val heading = routeMapFont(13.0, useMetropolitanFont, bold = true)
        val callout = NSMutableAttributedString.create(string = "")
        fun appendRun(text: String, font: UIFont, strike: Boolean = false) {
            val attributes = mutableMapOf<Any?, Any>(NSFontAttributeName to font)
            if (strike) attributes[NSStrikethroughStyleAttributeName] = 1
            callout.appendAttributedString(NSAttributedString.create(string = text, attributes = attributes))
        }
        appendRun(positionPrefix, heading)
        appendRun(stopName, heading, strike = status != null)
        if (status != null) appendRun(" (${status.label})", heading)
        if (!remark.isNullOrEmpty()) appendRun("\n$remark", routeMapFont(12.0, useMetropolitanFont), strike = status != null)
        return UILabel().apply {
            numberOfLines = 0
            textAlignment = NSTextAlignmentCenter
            preferredMaxLayoutWidth = 250.0
            attributedText = callout
        }
    }

    fun sectionIndex(): Int {
        return sectionIndex
    }

    fun index(): Int {
        return index
    }

    override fun title(): String? {
        return if (closure == null && !useMetropolitanFont) positionPrefix + stopName else null
    }

    override fun subtitle(): String? {
        return if (closure == null && !useMetropolitanFont) remark else null
    }

    fun location(): Coordinates {
        return location
    }

    override fun coordinate(): CValue<CLLocationCoordinate2D> {
        return appleCoordinates
    }

}

@OptIn(ExperimentalForeignApi::class)
inline fun Coordinates.toAppleCoordinates(): CValue<CLLocationCoordinate2D> {
    return CLLocationCoordinate2DMake(lat, lng)
}

@OptIn(ExperimentalForeignApi::class)
inline fun List<Coordinates>.toAppleCoordinates(placement: NativePlacement): CPointer<CLLocationCoordinate2D> {
    return placement.allocArray<CLLocationCoordinate2D>(size).also { array ->
        forEachIndexed { index, coordinates -> array[index].apply {
            this.latitude = coordinates.lat
            this.longitude = coordinates.lng
        } }
    }
}

@OptIn(ExperimentalForeignApi::class)
inline val MKMapView.zoom: Double get() {
    var angleCamera = camera.heading
    if (angleCamera > 270.0) {
        angleCamera = 360.0 - angleCamera
    } else if (angleCamera > 90.0) {
        angleCamera = (angleCamera - 180.0).absoluteValue
    }
    val angleRad = angleCamera.radians
    val (width, height) = frame.useContents { size.width to size.height }
    val spanStraight = width * region.useContents { span.longitudeDelta } / (width * cos(angleRad) + height * sin(angleRad))
    return log2(360.0 * ((width / 128.0) / spanStraight)) - 1.0
}

actual val isMapOverlayAlwaysOnTop: Boolean = false
