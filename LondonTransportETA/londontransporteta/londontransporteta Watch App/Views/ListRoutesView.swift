//
//  ListRouteView.swift
//  LondonTransportETA Watch App
//
//  Created by LOOHP on 22/12/2023.
//

import SwiftUI
import shared

struct ListRoutesView: AppScreenView {
    @State private var stopClosures: LondonBusStopClosureSnapshot?
    @State private var closureSubscription: Closeable?

    
    
    @StateObject private var lastLookupRoutes: StateFlowListObservable<LastLookupRoute>
    
    
    @State private var animationTick = 0
    
    let timer = Timer.publish(every: 5.5, on: .main, in: .common).autoconnect()
    
    let etaTimer = Timer.publish(every: Double(Shared().ETA_UPDATE_INTERVAL) / 1000, on: .main, in: .common).autoconnect()
    @State private var etaActive: [String: StopIndexedRouteSearchResultEntry] = [:]
    @State private var etaResults: ETAResultsContainer<NSString> = ETAResultsContainer()
    
    @Environment(\.isLuminanceReduced) var isLuminanceReduced
    @State var ambientMode = false
    
    @State var result: [StopIndexedRouteSearchResultEntry]
    @State var listType: RouteListType
    @State var showEta: Bool
    @State var showCircularOrigin: Bool
    @State var recentSort: RecentSortMode
    @State var proximitySortOrigin: Coordinates?
    @State var allowAmbient: Bool
    
    @State var routeGroupedByDirections: [GeneralDirection: [StopIndexedRouteSearchResultEntry]]
    @State var filterDirections: GeneralDirection?
    
    @State var activeSortMode: RouteSortPreference
    @State var sortedByMode: [RouteSortMode: [StopIndexedRouteSearchResultEntry]]
    @State var sortedResults: [StopIndexedRouteSearchResultEntry]
    
    @State var secondLineHeights: [StopIndexedRouteSearchResultEntry: CGFloat]
    
    private let appContext: AppActiveContextWatchOS
    private let replacementBusesLast: Bool
    
    init(appContext: AppActiveContextWatchOS, data: [String: Any], storage: KotlinMutableDictionary<NSString, AnyObject>) {
        self.appContext = appContext
        let replacementBusesLast = data["replacementBusesLast"] as? Bool ?? false
        self.replacementBusesLast = replacementBusesLast
        let rawResult = data["result"]! as! [Any]
        var casedResult: [StopIndexedRouteSearchResultEntry]
        if rawResult.isEmpty {
            casedResult = []
        } else if rawResult.first is StopIndexedRouteSearchResultEntry {
            casedResult = rawResult as! [StopIndexedRouteSearchResultEntry]
        } else {
            let a = rawResult as! [RouteSearchResultEntry]
            casedResult = a.map { StopIndexedRouteSearchResultEntry.Companion().fromRouteSearchResultEntry(resultEntry: $0) }
        }
        casedResult.removeAll(where: {
            if $0.route == nil {
                let route = registry(appContext).findRouteByKey(lookupKey: $0.routeKey, routeNumber: nil)
                if route == nil {
                    return true
                } else {
                    $0.route = route
                }
            }
            if $0.stopInfo != nil && $0.stopInfo!.data == nil {
                let stop = registry(appContext).getStopById(stopId: $0.stopInfo!.stopId)
                if stop == nil {
                    return true
                } else {
                    $0.stopInfo!.data = stop
                }
            }
            return false
        })
        casedResult = StopIndexedRouteSearchResultEntryKt.toStopIndexed(casedResult, instance: appContext)
        self.result = casedResult
        let listType = data["listType"] as? RouteListType ?? RouteListType.Companion().NORMAL
        self.listType = listType
        self.showEta = data["showEta"] as? Bool ?? false
        self.showCircularOrigin = data["showCircularOrigin"] as? Bool ?? false
        let recentSort = data["recentSort"] as? RecentSortMode ?? RecentSortMode.disabled
        self.recentSort = recentSort
        let proximitySortOrigin = data["proximitySortOrigin"] as? Coordinates
        self.proximitySortOrigin = proximitySortOrigin
        self.allowAmbient = data["allowAmbient"] as? Bool ?? false
        let activeSortMode = {
            if (recentSort.forcedMode) {
                return RouteSortPreference(routeSortMode: recentSort.defaultSortMode, filterTimetableActive: false)
            } else {
                let preference = Shared().routeSortModePreference[listType]
                let preferred = preference?.routeSortMode
                let routeSortMode: RouteSortMode
                if preferred == nil {
                    routeSortMode = RouteSortMode.normal
                } else {
                    if preferred!.isLegalMode(allowRecentSort: recentSort == RecentSortMode.choice, allowProximitySort: proximitySortOrigin != nil) {
                        routeSortMode = preferred!
                    } else {
                        routeSortMode = RouteSortMode.normal
                    }
                }
                let filterTimetableActive = preference?.filterTimetableActive == true
                return RouteSortPreference(routeSortMode: routeSortMode, filterTimetableActive: filterTimetableActive)
            }
        }()
        let routeGroupedByDirectionsRaw = RouteExtensionsKt.identifyGeneralDirections(casedResult, context: appContext)
        let routeGroupedByDirections = routeGroupedByDirectionsRaw.count > 1 ? routeGroupedByDirectionsRaw : [:]
        self.routeGroupedByDirections = routeGroupedByDirections
        self.filterDirections = nil
        self.activeSortMode = activeSortMode
        let sortedByMode = StopIndexedRouteSearchResultEntryKt.bySortModes(casedResult, context: appContext, recentSortMode: recentSort, includeFavouritesInRecent: listType != RouteListType.Companion().RECENT, prioritizeWithTimetable: false, proximitySortOrigin: proximitySortOrigin, replacementBusesLast: replacementBusesLast)
        self.sortedByMode = sortedByMode
        self.sortedResults = sortedByMode[activeSortMode.routeSortMode]!
        self.secondLineHeights = [:]
        self._lastLookupRoutes = StateObject(wrappedValue: StateFlowListObservable(stateFlow: Shared().lastLookupRoutes, initSubscribe: listType == RouteListType.Companion().RECENT))
    }
    
    var body: some View {
        ScrollViewReader { value in
            ScrollView(.vertical) {
                LazyVStack {
                    Spacer().frame(fixedSize: 10.scaled(appContext))
                    if !ambientMode {
                        if recentSort == RecentSortMode.forced {
                            Button(action: {
                                registry(appContext).clearLastLookupRoutes(context: appContext)
                                appContext.finish()
                            }) {
                                Image(systemName: "trash")
                                    .font(.metropolitan(size: 17.scaled(appContext, true)))
                                    .foregroundColor(.red)
                            }
                            .frame(width: 45.scaled(appContext), height: 45.scaled(appContext))
                            .clipShape(RoundedRectangle(cornerRadius: 25))
                            .buttonStyle(PlainButtonStyle())
                            .background {
                                colorInt(0xFF1A1A1A)
                                    .asColor()
                                    .clipShape(RoundedRectangle(cornerRadius: 25))
                            }
                            .ignoresSafeArea(.all)
                        } else if recentSort == RecentSortMode.choice || proximitySortOrigin != nil {
                            Button(action: {
                                activeSortMode = RouteSortPreference(routeSortMode: activeSortMode.routeSortMode.nextMode(allowRecentSort: recentSort == RecentSortMode.choice, allowProximitySort: proximitySortOrigin != nil), filterTimetableActive: activeSortMode.filterTimetableActive)
                            }) {
                                HStack {
                                    Image(systemName: "slider.horizontal.3")
                                        .font(.metropolitan(size: 17.scaled(appContext, true)))
                                    Text(activeSortMode.routeSortMode.extendedTitle.get(language: Shared().language))
                                        .font(.metropolitan(size: 17.scaled(appContext, true)))
                                }
                            }
                            .font(.metropolitan(size: 17.scaled(appContext), weight: .bold))
                            .frame(width: 170.scaled(appContext), height: 45.scaled(appContext))
                            .clipShape(RoundedRectangle(cornerRadius: 25))
                            .buttonStyle(PlainButtonStyle())
                            .background {
                                colorInt(0xFF1A1A1A)
                                    .asColor()
                                    .clipShape(RoundedRectangle(cornerRadius: 25))
                            }
                            .ignoresSafeArea(.all)
                            Button(action: {
                                activeSortMode = RouteSortPreference(routeSortMode: activeSortMode.routeSortMode, filterTimetableActive: !activeSortMode.filterTimetableActive)
                            }) {
                                HStack {
                                    CheckboxView(isChecked: .constant(activeSortMode.filterTimetableActive))
                                        .frame(fixedSize: 17.scaled(appContext, true))
                                        .allowsHitTesting(false)
                                    Text(("Prioritize In Service"))
                                        .font(.metropolitan(size: 17.scaled(appContext, true)))
                                }
                            }
                            .font(.metropolitan(size: 17.scaled(appContext), weight: .bold))
                            .frame(width: 170.scaled(appContext), height: 45.scaled(appContext))
                            .clipShape(RoundedRectangle(cornerRadius: 25))
                            .buttonStyle(PlainButtonStyle())
                            .background {
                                colorInt(0xFF1A1A1A)
                                    .asColor()
                                    .clipShape(RoundedRectangle(cornerRadius: 25))
                            }
                            .ignoresSafeArea(.all)
                            if !routeGroupedByDirections.isEmpty {
                                Button(action: {
                                    filterDirections = AppContextWatchOSKt.nextGeneralDirection(generalDirection: filterDirections, availableDirections: routeGroupedByDirections.keys.map { $0 })
                                }) {
                                    HStack {
                                        Image(systemName: "chevron.right.2")
                                            .font(.metropolitan(size: 17.scaled(appContext, true)))
                                        Text(AppContextWatchOSKt.getGeneralDirectionExtendedDisplayName(generalDirection: filterDirections).get(language: Shared().language))
                                            .font(.metropolitan(size: 17.scaled(appContext, true)))
                                    }
                                }
                                .font(.metropolitan(size: 17.scaled(appContext), weight: .bold))
                                .frame(width: 170.scaled(appContext), height: 45.scaled(appContext))
                                .clipShape(RoundedRectangle(cornerRadius: 25))
                                .buttonStyle(PlainButtonStyle())
                                .background {
                                    colorInt(0xFF1A1A1A)
                                        .asColor()
                                        .clipShape(RoundedRectangle(cornerRadius: 25))
                                }
                                .ignoresSafeArea(.all)
                            }
                        }
                    }
                    ForEach(sortedResults, id: \.uniqueKey) { route in
                        RouteRow(route: route)
                        Divider()
                    }
                }
            }
        }
        .onReceive(timer) { _ in
            self.animationTick += 1
        }
        .onReceive(etaTimer) { _ in
            if showEta {
                for (uniqueKey, entry) in etaActive {
                    fetchEta(appContext: appContext, stopId: entry.stopInfo!.stopId, stopIndex: entry.stopInfoIndex, co: entry.co, route: entry.route!) { etaResults.set(key: uniqueKey.asNs(), result: $0) }
                }
            }
        }
        .onChange(of: filterDirections) { _ in
            let filteredRoutes: [StopIndexedRouteSearchResultEntry] = {
                if routeGroupedByDirections.isEmpty || filterDirections == nil {
                    return result
                } else if let grouped = routeGroupedByDirections[filterDirections!] {
                    return grouped
                } else {
                    return []
                }
            }()
            sortedByMode = StopIndexedRouteSearchResultEntryKt.bySortModes(filteredRoutes, context: appContext, recentSortMode: recentSort, includeFavouritesInRecent: listType != RouteListType.Companion().RECENT, prioritizeWithTimetable: activeSortMode.filterTimetableActive, proximitySortOrigin: proximitySortOrigin, replacementBusesLast: replacementBusesLast)
            withAnimation() {
                sortedResults = sortedByMode[activeSortMode.routeSortMode]!
            }
        }
        .onChange(of: activeSortMode.filterTimetableActive) { _ in
            let filteredRoutes: [StopIndexedRouteSearchResultEntry] = {
                if routeGroupedByDirections.isEmpty || filterDirections == nil {
                    return result
                } else if let grouped = routeGroupedByDirections[filterDirections!] {
                    return grouped
                } else {
                    return []
                }
            }()
            sortedByMode = StopIndexedRouteSearchResultEntryKt.bySortModes(filteredRoutes, context: appContext, recentSortMode: recentSort, includeFavouritesInRecent: listType != RouteListType.Companion().RECENT, prioritizeWithTimetable: activeSortMode.filterTimetableActive, proximitySortOrigin: proximitySortOrigin, replacementBusesLast: replacementBusesLast)
            let preferred = Shared().routeSortModePreference[listType]
            if preferred == nil || activeSortMode != preferred {
                registry(appContext).setRouteSortModePreference(context: appContext, listType: listType, sortPreference: activeSortMode)
            }
            withAnimation() {
                sortedResults = sortedByMode[activeSortMode.routeSortMode]!
            }
        }
        .onChange(of: activeSortMode.routeSortMode) { _ in
            let preferred = Shared().routeSortModePreference[listType]
            if preferred == nil || activeSortMode != preferred {
                registry(appContext).setRouteSortModePreference(context: appContext, listType: listType, sortPreference: activeSortMode)
            }
            withAnimation() {
                sortedResults = sortedByMode[activeSortMode.routeSortMode]!
            }
        }
        .onChange(of: lastLookupRoutes.state) { _ in
            let sortedByMode = StopIndexedRouteSearchResultEntryKt.bySortModes(result, context: appContext, recentSortMode: recentSort, includeFavouritesInRecent: listType != RouteListType.Companion().RECENT, prioritizeWithTimetable: activeSortMode.filterTimetableActive, proximitySortOrigin: proximitySortOrigin, replacementBusesLast: replacementBusesLast)
            self.sortedByMode = sortedByMode
            withAnimation() {
                self.sortedResults = sortedByMode[activeSortMode.routeSortMode]!
            }
        }
        .onChange(of: isLuminanceReduced) { _ in
            ambientMode = isLuminanceReduced && allowAmbient
        }
        .onAppear {
            ambientMode = isLuminanceReduced && allowAmbient
            if closureSubscription == nil {
                closureSubscription = LondonBusStopClosures.shared.watch { stopClosures = $0 }
            }
        }
        .onDisappear {
            closureSubscription?.close()
            closureSubscription = nil
        }
    }
    
    @ViewBuilder func RouteRow(route: StopIndexedRouteSearchResultEntry) -> some View {


        let closure = route.co.name == "buses" ? route.stopInfo.flatMap {
            stopClosures?.status(stopId: $0.stopId, routeNumber: route.route!.routeNumber)
        } : nil
        let railLine = route.co.isRail ? route.co : nil
        let railEndpoints = railLine != nil ? registry(appContext).getLondonRailEndpoints(route: route.route!, co: route.co, stopId: route.stopInfo?.stopId) : nil
        let color = railLine.map { LondonRailDiagramKt.londonRailWatchColor(argb: $0.color).asColor() } ?? route.co.getColor(routeNumber: route.route!.routeNumber, elseColor: 0xFFFFFFFF as Int64).asColor()
        let dest = (railEndpoints?.second as? String).map { FormattedTextKt.asFormattedText($0, style: [].asKt()) } ?? route.resolvedDestFormatted(prependTo: false, context: appContext, style: KotlinArray(size: 0) { _ in nil }).get(language: Shared().language)
        let altSize = route.co.requireSmallerFontForRouteDisplay(routeNumber: route.route!.routeNumber)
        let routeNumber = route.co.getListDisplayRouteNumber(routeNumber: route.route!.routeNumber, shortened: true)
        let operatorName = railLine.map { FormattedTextKt.asFormattedText($0.modeLabel, style: [].asKt()) } ?? route.co.getDisplayFormattedName(routeNumber: route.route!.routeNumber, language: Shared().language, elseName: FormattedTextKt.asFormattedText("???", style: [].asKt()), elseColor: 0xFFFFFFFF as Int64)
        let secondLine: [AttributedString] = {
            var list: [AttributedString] = []
            if let days = registry(appContext).replacementBusOperatingDays(route: route.route!) {
                list.append(days.asAttributedString())
            }
            if listType == RouteListType.Companion().RECENT {
                list.append(appContext.formatDateTime(localDateTime: TimeUtilsKt.toLocalDateTime(Shared().findLookupRouteTime(routeKey: route.routeKey)?.int64Value ?? 0), includeTime: true).asAttributedString())
            }
            if route.stopInfo != nil {
                let stopName: LocalizedText
                stopName = route.stopInfo!.data!.name
                list.append(stopName.get(language: Shared().language).asAttributedString().withBusStopClosure(closure))
            }
            if railLine != nil {
                let origin = (railEndpoints?.first as? String) ?? route.route!.orig.en
                list.append("From \(origin)".asAttributedString())
            } else if (showCircularOrigin && route.route!.isCircular) {
                list.append(("From \(route.route!.orig.en)").asAttributedString(color: color.adjustBrightness(percentage: 0.75)))
            }
            if let routeRemark = route.co.getRouteRemarks(context: appContext, routeNumber: route.route!.routeNumber) {
                list.append(routeRemark.get(language: Shared().language).asAttributedString(color: color.adjustBrightness(percentage: 0.75)))
            }
            return list
        }()
        
        Button(action: {
            registry(appContext).addLastLookupRoute(routeKey: route.routeKey, context: appContext)
            let data = newAppDataConatiner()
            data["route"] = route
            if route.stopInfo != nil {
                data["stopId"] = route.stopInfo!.stopId
            }
            data["stopIndex"] = route.stopInfoIndex
            appContext.startActivity(appIntent: newAppIntent(appContext, AppScreen.listStops, data))
        }) {
            HStack(alignment: .center, spacing: 1.scaled(appContext)) {
                VStack(alignment: .leading, spacing: -3) {
                    Text(routeNumber.asAttributedString().withBusStopClosure(closure))
                        .frame(width: altSize ? 67.5.scaled(appContext, true) : 51.scaled(appContext, true), alignment: .leading)
                        .font(.metropolitan(size: altSize ? 18.scaled(appContext, true) : 21.scaled(appContext, true)))
                        .foregroundColor(color)
                    Text(operatorName.asAttributedString(defaultFontSize: 11.scaled(appContext, true)))
                        .font(.metropolitan(size: 11.scaled(appContext, true)))
                        .foregroundColor(color)
                }
                if secondLine.isEmpty {
                    HStack(alignment: .firstTextBaseline, spacing: 0) {
                        Text(RouteExtensionsKt.routeDestinationPrefix.get(language: Shared().language))
                            .font(.metropolitan(size: 13.scaled(appContext, true)))
                            .foregroundColor(color)
                        UserMarqueeText(
                            text: dest.asAttributedString(defaultFontSize: 17.scaled(appContext, true)),
                            font: UIFont.metropolitan(ofSize: 17.scaled(appContext, true), weight: Shared().disableBoldDest ? .regular : .bold),
                            marqueeStartDelay: 2,
                            marqueeAlignment: .leadingFirstTextBaseline
                        )
                        .foregroundColor(color)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                } else {
                    VStack(spacing: 0) {
                        HStack(alignment: .firstTextBaseline, spacing: 0) {
                            Text(RouteExtensionsKt.routeDestinationPrefix.get(language: Shared().language))
                                .font(.metropolitan(size: 13.scaled(appContext, true)))
                                .foregroundColor(color)
                            UserMarqueeText(
                                text: dest.asAttributedString(defaultFontSize: 17.scaled(appContext, true)),
                                font: UIFont.metropolitan(ofSize: 17.scaled(appContext, true), weight: Shared().disableBoldDest ? .regular : .bold),
                                marqueeStartDelay: 2,
                                marqueeAlignment: .leadingFirstTextBaseline
                            )
                            .foregroundColor(color)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        CrossfadeUserMarqueeText(
                            textList: secondLine,
                            state: isLuminanceReduced ? 0 : animationTick,
                            font: UIFont.metropolitan(ofSize: altSize ? 11.scaled(appContext, true) : 12.scaled(appContext, true)),
                            marqueeStartDelay: 2,
                            marqueeAlignment: .bottomLeading
                        )
                        .foregroundColor(colorInt(0xFFFFFFFF).asColor().adjustBrightness(percentage: 0.75))
                        .frame(maxWidth: .infinity, alignment: .topLeading)
                    }
                    .frame(maxWidth: .infinity, minHeight: secondLineHeights[route] ?? 0.0, alignment: .topLeading)
                }
                if showEta {
                    ListRoutesEtaView(appContext: appContext, etaState: etaResults.getState(key: route.uniqueKey.asNs()))
                }
            }
            .contentShape(Rectangle())
        }
        .frame(width: 170.scaled(appContext))
        .frame(minHeight: 37.scaled(appContext, true))
        .buttonStyle(PlainButtonStyle())
        .transition(AnyTransition.scale)
        .onAppear {
            if showEta {
                etaActive[route.uniqueKey] = route
                fetchEta(appContext: appContext, stopId: route.stopInfo!.stopId, stopIndex: route.stopInfoIndex, co: route.co, route: route.route!) { etaResults.set(key: route.uniqueKey.asNs(), result: $0) }
            }
        }
        .onDisappear {
            etaActive.removeValue(forKey: route.uniqueKey)
        }
    }
}

struct ListRoutesEtaView: View {
    
    @StateObject private var etaState: StateFlowNullableObservable<Registry.ETAQueryResult>
    
    private let appContext: AppActiveContextWatchOS
    
    init(appContext: AppActiveContextWatchOS, etaState: ETAResultsState) {
        self.appContext = appContext
        self._etaState = StateObject(wrappedValue: StateFlowNullableObservable(stateFlow: etaState.state))
    }
    
    var body: some View {
        ZStack {
            let optEta = etaState.state
            if optEta != nil {
                let eta = optEta!
                if !eta.isConnectionError {
                    if !(0..<60).contains(eta.nextScheduledBus) {
                        if eta.isRailEndOfLine {
                            Image(systemName: "arrow.forward.to.line.circle")
                                .font(.metropolitan(size: 17.scaled(appContext, true)))
                                .foregroundColor(colorInt(0xFF92C6F0).asColor())
                        } else {
                            Image(systemName: "clock")
                                .font(.metropolitan(size: 17.scaled(appContext, true)))
                                .foregroundColor(colorInt(0xFF92C6F0).asColor())
                        }
                    } else {
                        let text: AttributedString = {
                            if (Shared().etaDisplayMode.wearableShortTextClockTime) {
                                let text1 = Shared().getResolvedText(eta, seq: 1.asInt32(), etaDisplayMode: Shared().etaDisplayMode, context: appContext).resolvedClockTime.string.trimmingCharacters(in: .whitespaces)
                                return text1.replace("\\s+", "\n").asAttributedString(fontSize: 14.5.scaled(appContext, true))
                            } else {
                                let shortText = eta.firstLine.shortText
                                let text1 = shortText.first
                                let text2 = "\n" + shortText.second
                                return text1.asAttributedString(fontSize: 17.scaled(appContext, true)) + text2.asAttributedString(fontSize: 8.scaled(appContext, true))
                            }
                        }()
                        Text(eta.firstLine.shortText.isScheduled
                             ? text + "\n(Scheduled)".asAttributedString(fontSize: 7.5.scaled(appContext, true))
                             : text)
                            .multilineTextAlignment(.trailing)
                            .lineSpacing(0)
                            .frame(alignment: .trailing)
                            .foregroundColor(colorInt(0xFF92C6F0).asColor())
                    }
                }
            }
        }
        .frame(minWidth: 27.scaled(appContext, true), alignment: .trailing)
        .onAppear {
            etaState.subscribe()
        }
        .onDisappear {
            etaState.unsubscribe()
        }
    }
    
}
