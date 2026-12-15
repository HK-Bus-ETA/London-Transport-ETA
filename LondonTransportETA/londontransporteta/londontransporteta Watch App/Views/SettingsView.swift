//
//  ContentView.swift
//  LondonTransportETA Watch App
//
//  Created by LOOHP on 19/12/2023.
//

import SwiftUI
import WatchConnectivity
import shared

struct SettingsView: AppScreenView {
    
    let timer = Timer.publish(every: 5, on: .main, in: .common).autoconnect()
    
    private let appContext: AppActiveContextWatchOS
    
    @State private var historyEnabled = Shared().historyEnabled
    @State private var etaDisplayMode = Shared().etaDisplayMode
    @State private var disableMarquee = Shared().disableMarquee
    @State private var disableBoldDest = Shared().disableBoldDest
    
    @State private var phoneConnection = WearableConnectionState.noneDetected
    
    init(appContext: AppActiveContextWatchOS, data: [String: Any], storage: KotlinMutableDictionary<NSString, AnyObject>) {
        self.appContext = appContext
    }
    
    func relaunch(skipSplash: Bool = true) {
        let data = newAppDataConatiner()
        data["relaunch"] = AppScreen.settings
        if skipSplash {
            data["skipSplash"] = true
        }
        let intent = newAppIntent(appContext, AppScreen.main, data)
        intent.addFlags(flags: [AppIntentFlag.theNewTask, AppIntentFlag.clearTask, AppIntentFlag.noAnimation].asKt())
        appContext.startActivity(appIntent: intent)
        appContext.finishAffinity()
    }

    func invalidatePhoneCache() {
        if (WCSession.default.isReachable) {
            let payload = ["messageType": Shared().INVALIDATE_CACHE_ID]
            WCSession.default.sendMessage(payload) { _ in }
        }
    }
    
    var body: some View {
        ScrollView(.vertical) {
            LazyVStack {
                Spacer().frame(height: 25.0.scaled(appContext))
                SettingsButton(
                    onClick: {
                        registry(appContext).redownloadCatalogue(context: appContext)
                        invalidatePhoneCache()
                        relaunch(skipSplash: false)
                    },
                    icon: { (Image(systemName: "arrow.triangle.2.circlepath"), true) },
                    text: ("Update Route Database").asAttributedString(),
                    subText: ("\("Last updated"): \(registry(appContext).getLastUpdatedTime() != nil ? (appContext.formatDateTime(localDateTime: TimeUtilsKt.toLocalDateTime(registry(appContext).getLastUpdatedTime()!.int64Value), includeTime: true)) : ("Never"))").asAttributedString()
                )
                SettingsButton(
                    onClick: {
                        registry(appContext).setHistoryEnabled(historyEnabled: !Shared().historyEnabled, context: appContext)
                        historyEnabled = Shared().historyEnabled
                    },
                    icon: { (Image(systemName: historyEnabled ? "clock.arrow.circlepath" : "clock.badge.xmark"), true) },
                    text: ("Recent History").asAttributedString(),
                    subText: (historyEnabled ? ("Enabled") : ("Disabled")).asAttributedString()
                )
                SettingsButton(
                    onClick: {
                        registry(appContext).setEtaDisplayMode(etaDisplayMode: Shared().etaDisplayMode.next, context: appContext)
                        etaDisplayMode = Shared().etaDisplayMode
                    },
                    icon: {
                        switch etaDisplayMode {
                        case .countdown:
                            return (Image(systemName: "timer"), true)
                        case .clockTime:
                            return (Image(systemName: "clock"), true)
                        default:
                            return (Image(systemName: "arrow.triangle.2.circlepath"), true)
                        }
                    },
                    text: ("Clock Time Display Mode").asAttributedString(),
                    subText: {
                        switch etaDisplayMode {
                        case .countdown:
                            return "Countdown"
                        case .clockTime:
                            return "Clock Time"
                        default:
                            return "Clock Time + Countdown"
                        }
                    }()
                )
                SettingsButton(
                    onClick: {
                        registry(appContext).setDisableMarquee(disableMarquee: !Shared().disableMarquee, context: appContext)
                        disableMarquee = Shared().disableMarquee
                    },
                    icon: { (Image(systemName: "textformat.abc.dottedunderline"), true) },
                    text: ("Text Marquee Mode").asAttributedString(),
                    subText: (disableMarquee ? ("Disable Text Marquee") : ("Enable Text Marquee")).asAttributedString()
                )
                SettingsButton(
                    onClick: {
                        let useMetropolitanFont = Shared().useMetropolitanFont.value.boolValue
                        registry(appContext).setUseMetropolitanFont(useMetropolitanFont: !useMetropolitanFont, context: appContext)
                    },
                    icon: { (Image(systemName: "textformat"), true) },
                    text: "App Font".asAttributedString(),
                    subText: (Shared().useMetropolitanFont.value.boolValue ? "Metropolitan Line" : "System Font").asAttributedString()
                )
                SettingsButton(
                    onClick: {
                        registry(appContext).setDisableBoldDest(disableBoldDest: !Shared().disableBoldDest, context: appContext)
                        disableBoldDest = Shared().disableBoldDest
                    },
                    icon: { (Image(systemName: "bold"), true) },
                    text: ("Destination Text Format").asAttributedString(),
                    subText: (disableBoldDest ? ("Disable Bold") : ("Enable Bold")).asAttributedString()
                )
                switch phoneConnection {
                case .connected:
                    SettingsButton(
                        icon: { (Image(systemName: "iphone"), true) },
                        text: ("Mobile Sync").asAttributedString(),
                        subText: ("Connected ✓").asAttributedString()
                    )
                case .paired:
                    SettingsButton(
                        icon: { (Image(systemName: "iphone"), true) },
                        text: ("Mobile Sync").asAttributedString(),
                        subText: ("Paired (Mobile App in the Background)").asAttributedString()
                    )
                default:
                    SettingsButton(
                        onClick: appContext.handleWebpages(url: Shared_watchosKt.BASE_URL, longClick: false, haptics: hapticsFeedback()),
                        icon: { (Image(systemName: "iphone"), true) },
                        text: ("Mobile App").asAttributedString()
                    )
                }
                SettingsButton(
                    onClick: appContext.handleWebpages(url: Shared_watchosKt.BASE_URL, longClick: false, haptics: hapticsFeedback()),
                    icon: { (Image(systemName: "square.and.arrow.up"), true) },
                    text: ("Share App").asAttributedString()
                )
                SettingsButton(
                    onClick: appContext.handleWebpages(url: SharedKt.LONDON_PRIVACY_POLICY_URL, longClick: false, haptics: hapticsFeedback()),
                    icon: { (Image(systemName: "person.fill"), true) },
                    text: "Privacy Policy".asAttributedString()
                )
                SettingsButton(
                    icon: { (Image(systemName: "applewatch"), true) },
                    text: ("App Platform").asAttributedString(),
                    subText: "watchOS".asAttributedString()
                )
                SettingsButton(
                    onClick:  appContext.handleWebpages(url: "https://apps.apple.com/app/id6842063073", longClick: false, haptics: hapticsFeedback()),
                    onLongClick: appContext.handleWebpages(url: "https://loohpjames.com", longClick: true, haptics: hapticsFeedback()),
                    icon: { (Image("icon_circle"), false) },
                    text: "\("London Transport ETA") v\(appContext.versionName) (\(appContext.versionCode.description))".asAttributedString(),
                    subText: "@LoohpJames".asAttributedString()
                )
                Spacer().frame(height: 25.0.scaled(appContext))
            }
        }
        .onReceive(timer) { _ in
            if WCSession.default.isReachable {
                phoneConnection = WearableConnectionState.connected
            } else if WCSession.default.isCompanionAppInstalled {
                phoneConnection = WearableConnectionState.paired
            } else {
                phoneConnection = WearableConnectionState.noneDetected
            }
        }
    }
    
    func SettingsButton(
        onClick: @escaping () -> Void = { /* do nothing */ },
        onLongClick: @escaping () -> Void = { /* do nothing */ },
        icon: @escaping () -> (Image, Bool),
        text: AttributedString,
        subText: AttributedString? = nil
    ) -> some View {
        return Button(action: { /* do nothing */ }) {
            HStack(alignment: .center, spacing: 2.scaled(appContext)) {
                ZStack(alignment: .topLeading) {
                    Text("").frame(maxHeight: .infinity)
                    ZStack {
                        Circle()
                            .fill(colorInt(0xFF3D3D3D).asColor())
                            .frame(width: 30.scaled(appContext), height: 30.scaled(appContext))
                        let (image, isIcon) = icon()
                        if isIcon {
                            image
                                .resizable()
                                .aspectRatio(contentMode: .fit)
                                .frame(width: 17.scaled(appContext, true), height: 17.scaled(appContext, true))
                                .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                        } else {
                            image
                                .resizable()
                                .aspectRatio(contentMode: .fit)
                                .frame(width: 17.scaled(appContext, true), height: 17.scaled(appContext, true))
                        }
                    }
                }.frame(maxHeight: .infinity)
                VStack(spacing: 0) {
                    Text(text)
                        .font(.metropolitan(size: 16.scaled(appContext, true)))
                        .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                        .lineSpacing(0)
                        .multilineTextAlignment(.leading)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .fixedSize(horizontal: false, vertical: true)
                    if subText != nil {
                        Text(subText!)
                            .font(.metropolitan(size: 12.scaled(appContext, true)))
                            .foregroundColor(colorInt(0xFFFFFFFF).asColor())
                            .lineSpacing(0)
                            .multilineTextAlignment(.leading)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(10.scaled(appContext))
        }
        .buttonStyle(PlainButtonStyle())
        .background { colorInt(0xFF1A1A1A).asColor() }
        .frame(width: 178.0.scaled(appContext))
        .frame(minHeight: 47.0.scaled(appContext, true))
        .clipShape(RoundedRectangle(cornerRadius: 23.5.scaled(appContext)))
        .padding(.vertical, 1.scaled(appContext))
        .simultaneousGesture(
            LongPressGesture()
                .onEnded { _ in
                    playHaptics()
                    onLongClick()
                }
        )
        .highPriorityGesture(
            TapGesture()
                .onEnded { _ in
                    onClick()
                }
        )
    }
}
