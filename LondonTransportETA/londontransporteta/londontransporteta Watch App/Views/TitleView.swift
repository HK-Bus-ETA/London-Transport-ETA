//
//  ContentView.swift
//  LondonTransportETA Watch App
//
//  Created by LOOHP on 19/12/2023.
//

import SwiftUI
import shared

struct TitleView: AppScreenView {
    
    private let appContext: AppActiveContextWatchOS

    @State private var appAlert: AppAlert?

    init(appContext: AppActiveContextWatchOS, data: [String: Any], storage: KotlinMutableDictionary<NSString, AnyObject>) {
        self.appContext = appContext
    }
    
    var body: some View {
        VStack {
            Spacer().frame(height: 25.0.scaled(appContext))
            Button(action: {
                appContext.startActivity(appIntent: newAppIntent(appContext, AppScreen.search))
            }) {
                Text("Search Routes")
                    .font(.metropolitan(size: min(22.scaled(appContext, true), 24.scaled(appContext)), weight: .bold))
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background { colorInt(0xFF1A1A1A).asColor() }
            }
            .frame(width: 178.0.scaled(appContext), height: 53.0.scaled(appContext))
            .clipShape(RoundedRectangle(cornerRadius: 50))
            .buttonStyle(PlainButtonStyle())
            Button(action: {
                appContext.startActivity(appIntent: newAppIntent(appContext, AppScreen.nearby))
            }) {
                Text("Nearby Routes")
                    .font(.metropolitan(size: min(22.scaled(appContext, true), 24.scaled(appContext)), weight: .bold))
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background { colorInt(0xFF1A1A1A).asColor() }
            }
            .frame(width: 178.0.scaled(appContext), height: 53.0.scaled(appContext))
            .clipShape(RoundedRectangle(cornerRadius: 50))
            .buttonStyle(PlainButtonStyle())
            HStack {
                Button(action: {
                    appContext.startActivity(appIntent: newAppIntent(appContext, AppScreen.settings))
                }) {
                    if belowWidgetVersion {
                        Image(systemName: "gearshape.fill")
                            .font(.metropolitan(size: min(22.scaled(appContext, true), 24.scaled(appContext))))
                            .foregroundColor(.white)
                    } else {
                        Text("Settings")
                            .font(.metropolitan(size: min(22.scaled(appContext, true), 24.scaled(appContext)), weight: .bold))
                    }
                }
                .frame(height: 53.0.scaled(appContext))
                .frame(maxWidth: .infinity)
                .clipShape(RoundedRectangle(cornerRadius: 50))
                .buttonStyle(PlainButtonStyle())
                .background {
                    colorInt(0xFF1A1A1A)
                        .asColor()
                        .clipShape(RoundedRectangle(cornerRadius: 50))
                }
                Button(action: {
                    appContext.startActivity(appIntent: newAppIntent(appContext, AppScreen.fav))
                }) {
                    Image(systemName: "star.fill")
                        .font(.metropolitan(size: min(22.scaled(appContext, true), 24.scaled(appContext))))
                        .foregroundColor(.yellow)
                }
                .frame(width: 55.0.scaled(appContext), height: 53.0.scaled(appContext))
                .clipShape(RoundedRectangle(cornerRadius: 50))
                .buttonStyle(PlainButtonStyle())
                .background {
                    colorInt(0xFF1A1A1A)
                        .asColor()
                        .clipShape(RoundedRectangle(cornerRadius: 50))
                }
                if belowWidgetVersion {
                    Button(action: {
                        appContext.startActivity(appIntent: newAppIntent(appContext, AppScreen.etaTileList))
                        appContext.finishAffinity()
                    }) {
                        Image(systemName: "info.circle.fill")
                            .font(.metropolitan(size: min(21.scaled(appContext, true), 24.scaled(appContext))))
                            .foregroundColor(.red)
                    }
                    .frame(width: 55.0.scaled(appContext), height: 53.0.scaled(appContext))
                    .clipShape(RoundedRectangle(cornerRadius: 50))
                    .buttonStyle(PlainButtonStyle())
                    .background {
                        colorInt(0xFF1A1A1A)
                            .asColor()
                            .clipShape(RoundedRectangle(cornerRadius: 50))
                    }
                }
            }
            VStack {
                if let alert = appAlert {
                    if let url = alert.url() {
                        alertLabel(alert)
                            .onTapGesture {
                                appContext.handleWebpages(url: url, longClick: false, haptics: hapticsFeedback())()
                            }
                    } else {
                        alertLabel(alert)
                    }
                } else {
                    Text("London Transport ETA")
                        .font(.metropolitan(size: 12.scaled(appContext)))
                    Text("v\(appContext.versionName) (\(appContext.versionCode.description)) @loohpjames")
                        .font(.metropolitan(size: 11.scaled(appContext))).padding(.bottom)
                }
            }
            .frame(height: 26.scaled(appContext, true))
            .padding(.bottom)
        }
        .padding()
        .task { @MainActor in
            while !Task.isCancelled {
                let alert = try? await AppContextWatchOSKt.getAppAlert(context: appContext)
                guard !Task.isCancelled else { return }
                appAlert = alert
                do {
                    try await Task.sleep(nanoseconds: 30_000_000_000)
                } catch {
                    return
                }
            }
        }
    }

    private func alertLabel(_ alert: AppAlert) -> some View {
        Text(alert.content?.en ?? "")
            .lineLimit(2)
            .lineSpacing(0)
            .autoResizing(maxSize: 19.scaled(appContext, true), minSize: 11.scaled(appContext))
            .multilineTextAlignment(.center)
            .foregroundColor(colorInt(0xFFFF6161).asColor())
            .padding(.horizontal, 10.scaled(appContext))
    }
}
