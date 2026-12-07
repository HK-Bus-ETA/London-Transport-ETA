//
//  EtaView.swift
//  LondonTransportETA Watch App
//
//  Created by LOOHP on 22/12/2023.
//

import SwiftUI
import shared

struct EtaMenuView: AppScreenView {

    

    @StateObject private var favouriteRouteStops = StateFlowListObservable(stateFlow: Shared().favoriteRouteStops)

    @State private var stopId: String
    @State private var co: Operator
    @State private var index: Int
    @State private var stop: Stop
    @State private var route: Route
    @State private var resolvedDestName: LocalizedFormattedText
    @State private var offsetStart: Int

    @State private var stopList: [Registry.StopData]

    @State private var selectedGroup: LocalizedText

    private let appContext: AppActiveContextWatchOS

    init(appContext: AppActiveContextWatchOS, data: [String: Any], storage: KotlinMutableDictionary<NSString, AnyObject>) {
        self.appContext = appContext
        let stopId = data["stopId"] as! String
        self.stopId = stopId
        let co = data["co"] as! Operator
        self.co = co
        let index = data["index"] as! Int
        self.index = index
        self.stop = data["stop"] as! Stop
        let route = data["route"] as! Route
        self.route = route
        self.offsetStart = data["offsetStart"] as? Int ?? 0
        let stopList = registry(appContext).getAllStops(routeNumber: route.routeNumber, bound: route.idBound(co: co), co: co)
        self.stopList = stopList
        let stopData = stopList.enumerated().filter { $0.element.stopId == stopId }.min(by: { abs($0.offset - index) < abs($1.offset - index) })?.element
        let branches = registry(appContext).getAllBranchRoutes(routeNumber: route.routeNumber, bound: route.idBound(co: co), co: co)
        let currentBranch = AppContextWatchOSKt.findMostActiveRoute(TimetableUtilsKt.currentBranchStatus(branches, time: TimeUtilsKt.currentLocalDateTime(), context: appContext, resolveSpecialRemark: false))
        self.resolvedDestName = {
            if co.isTrain {
                return route.resolvedDest(prependTo: true).asFormattedText(style: KotlinArray(size: 0) { _ in nil })
            } else if stopData?.branchIds.contains(currentBranch) != false {
                return route.resolvedDestWithBranchFormatted(prependTo: true, branch: currentBranch, selectedStop: index.asInt32(), selectedStopId: stopId, context: appContext, style: KotlinArray(size: 0) { _ in nil })
            } else {
                return route.resolvedDestFormatted(prependTo: true, style: KotlinArray(size: 0) { _ in nil })
            }
        }()
        self.offsetStart = data["offsetStart"] as? Int ?? 0
        self.stopList = registry(appContext).getAllStops(routeNumber: route.routeNumber, bound: route.idBound(co: co), co: co)
        self.selectedGroup = typedValue(Shared().favoriteRouteStops).first!.name
    }

    var body: some View {
        ScrollViewReader { value in
            ScrollView(.vertical) {
                VStack(alignment: .center, spacing: 1.scaled(appContext)) {
                    Spacer().frame(fixedSize: 10.scaled(appContext))
                    VStack(alignment: .center) {
                        let stopName = {
                            return stop.name
                        }()
                        Text(co.isTrain ? stopName.get(language: Shared().language) : "\(index). \(stopName.get(language: Shared().language))")
                            .multilineTextAlignment(.center)
                            .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                            .lineLimit(2)
                            .autoResizing(maxSize: 23.scaled(appContext, true), weight: .bold)
                        if (stop.remark != nil) {
                            Text(stop.remark!.get(language: Shared().language))
                                .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                                .lineLimit(1)
                                .autoResizing(maxSize: 13.scaled(appContext, true))
                        }
                        Text(co.getDisplayRouteNumber(routeNumber: route.routeNumber, shortened: false).asAttributedString() + " ".asAttributedString() + resolvedDestName.get(language: Shared().language).asAttributedString(defaultFontSize: 12.scaled(appContext, true)))
                            .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                            .lineLimit(1)
                            .autoResizing(maxSize: 12.scaled(appContext, true))
                    }
                    Spacer().frame(fixedSize: 10.scaled(appContext))
                    Text("More Info & Actions")
                        .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                        .lineLimit(1)
                        .autoResizing(maxSize: 14.scaled(appContext, true))
                    Spacer().frame(fixedSize: 5.scaled(appContext))
                    Spacer().frame(fixedSize: 5.scaled(appContext))
                    SearchNearbyButton()
                    Spacer().frame(fixedSize: 5.scaled(appContext))
                    OpenOnMapsButton(stopName: stop.name, lat: stop.location.lat, lng: stop.location.lng)
                    Spacer().frame(fixedSize: 10.scaled(appContext))
                    Text("Set Favourite Routes")
                        .font(.metropolitan(size: 14.scaled(appContext, true)))
                        .foregroundColor(.white)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 20.scaled(appContext))
                    Text("Route stops can be used in Tiles")
                        .font(.metropolitan(size: 10.scaled(appContext, true)))
                        .foregroundColor(.white)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 20.scaled(appContext))
                    Spacer().frame(height: 5.scaled(appContext))
                    Spacer().frame(fixedSize: 10.scaled(appContext))
                    Button(action: {
                        let current = selectedGroup
                        let index = favouriteRouteStops.state.firstIndex { $0.name == current }!
                        selectedGroup = index + 1 >= favouriteRouteStops.state.count ? favouriteRouteStops.state.first!.name : favouriteRouteStops.state[index + 1].name
                    }) {
                        Text(selectedGroup.get(language: Shared().language))
                            .font(.metropolitan(size: 17.scaled(appContext, true), weight: .bold))
                            .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                    }
                    .frame(width: 160.scaled(appContext), height: 35.scaled(appContext))
                    .clipShape(RoundedRectangle(cornerRadius: 25))
                    .buttonStyle(PlainButtonStyle())
                    .background {
                        colorInt(0xFF1A1A1A)
                            .asColor()
                            .clipShape(RoundedRectangle(cornerRadius: 25))
                    }
                    Spacer().frame(fixedSize: 5.scaled(appContext))
                    AddThisStopFavButton()
                    Spacer().frame(fixedSize: 5.scaled(appContext))
                    AddAnyStopFavButton()
                    Spacer().frame(fixedSize: 10.scaled(appContext))
                }
            }
        }
        .onAppear {
            favouriteRouteStops.subscribe()
        }
        .onDisappear {
            favouriteRouteStops.unsubscribe()
        }
    }

    func OpenOnMapsButton(stopName: LocalizedText, lat: Double, lng: Double) -> some View {
        Button(action: { /* do nothing */ }) {
            HStack(alignment: .center, spacing: 2.scaled(appContext)) {
                ZStack(alignment: .topLeading) {
                    Text("").frame(maxHeight: .infinity)
                    ZStack {
                        Circle()
                            .fill(colorInt(0xFF3D3D3D).asColor())
                            .frame(width: 30.scaled(appContext), height: 30.scaled(appContext))
                        Image(systemName: "map")
                            .resizable()
                            .aspectRatio(contentMode: .fit)
                            .frame(width: 17.scaled(appContext, true), height: 17.scaled(appContext, true))
                            .foregroundColor(colorInt(0xFF4CFF00).asColor())
                    }
                }.frame(maxHeight: .infinity)
                Text("Open Stop Location on Maps")
                    .font(.metropolitan(size: 14.5.scaled(appContext, true), weight: .bold))
                    .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                    .lineLimit(2)
                    .lineSpacing(0)
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(10.scaled(appContext))
            .background { colorInt(0xFF1A1A1A).asColor() }
        }
        .buttonStyle(PlainButtonStyle())
        .frame(width: 178.0.scaled(appContext), height: 47.0.scaled(appContext, true))
        .clipShape(RoundedRectangle(cornerRadius: 23.5.scaled(appContext)))
        .simultaneousGesture(
            LongPressGesture()
                .onEnded { _ in
                    appContext.handleOpenMaps(lat: lat, lng: lng, label: stopName.get(language: Shared().language), longClick: true, haptics: hapticsFeedback())()
                }
        )
        .highPriorityGesture(
            TapGesture()
                .onEnded { _ in
                    appContext.handleOpenMaps(lat: lat, lng: lng, label: stopName.get(language: Shared().language), longClick: false, haptics: hapticsFeedback())()
                }
        )
    }


    func SearchNearbyButton() -> some View {
        Button(action: { /* do nothing */ }) {
            HStack(alignment: .center, spacing: 2.scaled(appContext)) {
                ZStack(alignment: .topLeading) {
                    Text("").frame(maxHeight: .infinity)
                    ZStack {
                        Circle()
                            .fill(colorInt(0xFF3D3D3D).asColor())
                            .frame(width: 30.scaled(appContext), height: 30.scaled(appContext))
                        Image(systemName: "bus.doubledecker")
                            .resizable()
                            .aspectRatio(contentMode: .fit)
                            .frame(width: 17.scaled(appContext, true), height: 17.scaled(appContext, true))
                            .foregroundColor(colorInt(0xFFFFE15E).asColor())
                    }
                }.frame(maxHeight: .infinity)
                Text("Find Nearby Interchanges")
                    .font(.metropolitan(size: 14.5.scaled(appContext, true), weight: .bold))
                    .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                    .lineLimit(2)
                    .lineSpacing(0)
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(10.scaled(appContext))
            .background { colorInt(0xFF1A1A1A).asColor() }
        }
        .buttonStyle(PlainButtonStyle())
        .frame(width: 178.0.scaled(appContext), height: 47.0.scaled(appContext, true))
        .clipShape(RoundedRectangle(cornerRadius: 23.5.scaled(appContext)))
        .simultaneousGesture(
            LongPressGesture()
                .onEnded { _ in
                    playHaptics()
                    let data = newAppDataConatiner()
                    data["interchangeSearch"] = true
                    data["lat"] = stop.location.lat
                    data["lng"] = stop.location.lng
                    data["exclude"] = route.co.map { "\($0.name),\(route.routeNumber)" }
                    appContext.startActivity(appIntent: newAppIntent(appContext, AppScreen.nearby, data))
                }
        )
        .highPriorityGesture(
            TapGesture()
                .onEnded { _ in
                    let data = newAppDataConatiner()
                    data["interchangeSearch"] = true
                    data["lat"] = stop.location.lat
                    data["lng"] = stop.location.lng
                    data["exclude"] = route.co.map { "\($0.name),\(route.routeNumber)" }
                    appContext.startActivity(appIntent: newAppIntent(appContext, AppScreen.nearby, data))
                }
        )
    }

    func AddThisStopFavButton() -> some View {
        let same = FavouriteRouteGroupKt.getByName(favouriteRouteStops.state, name: selectedGroup)!.findSame(stopId: stopId, co: co, index: index.asInt32(), stop: stop, route: route)
        let alreadySet = same.contains { $0.favouriteStopMode == FavouriteStopMode.fixed }
        return Button(action: { /* do nothing */ }) {
            HStack(alignment: .center, spacing: 2.scaled(appContext)) {
                ZStack(alignment: .topLeading) {
                    Text("").frame(maxHeight: .infinity)
                    ZStack {
                        Circle()
                            .fill(colorInt(0xFF3D3D3D).asColor())
                            .frame(width: 30.scaled(appContext), height: 30.scaled(appContext))
                        Image(systemName: "star.fill")
                            .resizable()
                            .aspectRatio(contentMode: .fit)
                            .frame(width: 17.scaled(appContext, true), height: 17.scaled(appContext, true))
                            .foregroundColor(colorInt(0xFFFFFF00).asColor())
                    }
                }.frame(maxHeight: .infinity)
                Text(alreadySet ? ("Added This Route Stop") : ("Add This Route Stop"))
                    .font(.metropolitan(size: 14.5.scaled(appContext, true), weight: .bold))
                    .foregroundColor(colorInt(0xFFFFFFFF).asColor().adjustBrightness(percentage: alreadySet ? 0.5 : 1))
                    .lineLimit(2)
                    .lineSpacing(0)
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(10.scaled(appContext))
        }
        .disabled(alreadySet)
        .buttonStyle(PlainButtonStyle())
        .background { colorInt(0xFF1A1A1A).asColor() }
        .frame(width: 178.0.scaled(appContext), height: 47.0.scaled(appContext, true))
        .clipShape(RoundedRectangle(cornerRadius: 23.5.scaled(appContext)))
        .highPriorityGesture(
            TapGesture()
                .onEnded { _ in
                    if (!alreadySet) {
                        let fav = FavouriteRouteStop(stopId: stopId, co: co, index: index.asInt32(), stop: stop, route: route, favouriteStopMode: FavouriteStopMode.fixed)
                        var updated = typedValue(Shared().favoriteRouteStops).map { $0 }
                        let groupIndex = Int(FavouriteRouteGroupKt.indexOfName(updated, name: selectedGroup))
                        updated[groupIndex] = updated[groupIndex].add(favouriteRouteStop: fav)
                        registry(appContext).setFavouriteRouteGroups(favouriteRouteStops: updated, context: appContext)
                    }
                }
        )
    }

    func AddAnyStopFavButton() -> some View {
        let same = FavouriteRouteGroupKt.getByName(favouriteRouteStops.state, name: selectedGroup)!.findSame(stopId: stopId, co: co, index: index.asInt32(), stop: stop, route: route)
        let alreadySet = same.contains { $0.favouriteStopMode == FavouriteStopMode.closest }
        return Button(action: { /* do nothing */ }) {
            HStack(alignment: .center, spacing: 2.scaled(appContext)) {
                ZStack(alignment: .topLeading) {
                    Text("").frame(maxHeight: .infinity)
                    ZStack {
                        Circle()
                            .fill(colorInt(0xFF3D3D3D).asColor())
                            .frame(width: 30.scaled(appContext), height: 30.scaled(appContext))
                        Image(systemName: "star.fill")
                            .resizable()
                            .aspectRatio(contentMode: .fit)
                            .frame(width: 17.scaled(appContext, true), height: 17.scaled(appContext, true))
                            .foregroundColor(colorInt(0xFFFFFF00).asColor())
                    }
                }.frame(maxHeight: .infinity)
                Text(alreadySet ? ("Added Any Closest Stop on This Route") : ("Add Any Closes Stop on Route"))
                    .font(.metropolitan(size: 14.5.scaled(appContext, true), weight: .bold))
                    .foregroundColor(colorInt(0xFFFFFFFF).asColor().adjustBrightness(percentage: alreadySet ? 0.5 : 1))
                    .lineLimit(2)
                    .lineSpacing(0)
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(10.scaled(appContext))
        }
        .disabled(alreadySet)
        .buttonStyle(PlainButtonStyle())
        .background { colorInt(0xFF1A1A1A).asColor() }
        .frame(width: 178.0.scaled(appContext), height: 47.0.scaled(appContext, true))
        .clipShape(RoundedRectangle(cornerRadius: 23.5.scaled(appContext)))
        .highPriorityGesture(
            TapGesture()
                .onEnded { _ in
                    if (!alreadySet) {
                        let fav = FavouriteRouteStop(stopId: stopId, co: co, index: index.asInt32(), stop: stop, route: route, favouriteStopMode: FavouriteStopMode.closest)
                        var updated = typedValue(Shared().favoriteRouteStops).map { $0 }
                        let groupIndex = Int(FavouriteRouteGroupKt.indexOfName(updated, name: selectedGroup))
                        updated[groupIndex] = updated[groupIndex].remove(favouriteRouteStop: fav).add(favouriteRouteStop: fav)
                        registry(appContext).setFavouriteRouteGroups(favouriteRouteStops: updated, context: appContext)
                    }
                }
        )
    }

}
