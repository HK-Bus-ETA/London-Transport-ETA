//
//  FavouriteRoutesWidgetWatchExtension.swift
//  FavouriteRoutesWidgetWatchExtensionExtension
//
//  Created by LOOHP on 18/4/2024.
//

import WidgetKit
import SwiftUI
import shared

private func widgetDestinationText(_ destination: String, operatorName: String, size: CGFloat) -> Text {
    let formatted = WidgetHelperKt.formatWidgetDestination(destination: destination, operatorName: operatorName)
    return formatted.content.reduce(Text("")) { text, part in
        let isSmall = part.style.contains { $0 is SmallContentStyle }
        return text + Text(part.string).font(.system(size: isSmall ? size * 0.8 : size, weight: .bold))
    }
}

struct Provider: AppIntentTimelineProvider {
    
    func recommendations() -> [AppIntentRecommendation<ConfigurationAppIntent>] {
        return favouriteRouteGroupNames().map { favouriteRouteGroupEntries($0) }.filter { $0 != nil }.flatMap { $0! }.map {
            let intent = ConfigurationAppIntent()
            intent.selectedRoute = $0
            return AppIntentRecommendation(intent: intent, description: Text($0.displayName))
        }
    }
    
    func placeholder(in context: Context) -> SimpleEntry {
        defer { restrictKotlinHeap() }
        let extendedData = produceExtendedWidgetData(nil, true)
        return SimpleEntry(configuration: ConfigurationAppIntent(), extendedData: extendedData)
    }

    func snapshot(for configuration: ConfigurationAppIntent, in context: Context) async -> SimpleEntry {
        defer { restrictKotlinHeap() }
        let extendedData = produceExtendedWidgetData(configuration, context.isPreview)
        return SimpleEntry(configuration: configuration, extendedData: extendedData)
    }
    
    func timeline(for configuration: ConfigurationAppIntent, in context: Context) async -> Timeline<SimpleEntry> {
        defer { restrictKotlinHeap() }
        let extendedData = produceExtendedWidgetData(configuration, context.isPreview)
        let firstService = extendedData?.getEtaLines(size: 1).first?.date?.toLocalDate()
        let quickestUpdate = .now + 300
        let latestUpdate = .now + 1200
        let nextUpdate = firstService == nil ? quickestUpdate : min(max(quickestUpdate, firstService!), latestUpdate)
        return Timeline(entries: [SimpleEntry(configuration: configuration, extendedData: extendedData)], policy: .after(nextUpdate))
    }
    
    func produceExtendedWidgetData(_ configuration: ConfigurationAppIntent?, _ preview: Bool) -> ExtendedWidgetData? {
        return autoreleasepool {
            restrictKotlinHeap()
            if let route = configuration?.selectedRoute {
                if preview {
                    return WidgetHelperKt.buildPreviewWidgetData(destName: route.dest)
                } else {
                    return WidgetHelperKt.buildWidgetData(precomputedData: route.precomputedData)
                }
            } else {
                return nil
            }
        }
    }
}

struct SimpleEntry: TimelineEntry {
    let date: Date = Date()
    let configuration: ConfigurationAppIntent
    let extendedData: ExtendedWidgetData?
}

struct FavouriteRoutesWidgetWatchExtensionEntryView : View {
    
    var entry: Provider.Entry
    @Environment(\.widgetFamily) var widgetFamily
    @Environment(\.colorScheme) var colorScheme

    var body: some View {
        if isNewInstall() {
            VStack(alignment: .center, spacing: 0) {
                Text("Please open the app")
                    .multilineTextAlignment(.center)
                    .padding(.top)
            }
            .containerBackground(.fill.tertiary, for: .widget)
        } else {
            if let route = entry.configuration.selectedRoute {
                let etaLines = entry.extendedData?.getEtaLines(size: 3)
                let colors = route.coDisplay.map { $0.color }.filter { $0 != nil }.map { $0!.asColor() }
                let backgroundColors = colors.map { $0.adjustBrightness(percentage: colorScheme == .light ? 1.6 : 0.4) }
                let textBackground = backgroundColors.first ?? (colorScheme == .light ? .white : .black)
                VStack(alignment: .leading, spacing: 0) {
                    HStack(alignment: .center, spacing: 10) {
                        HStack(alignment: .firstTextBaseline, spacing: 0) {
                            ForEach(route.coDisplay.indices, id: \.self) { index in
                                let part = route.coDisplay[index]
                                Text(part.string)
                                    .font(.system(size: 14.dynamicSize()))
                                    .foregroundColor(part.color?.asColor().adjustBrightness(percentage: colorScheme == .light ? 0.7 : 1.0).withWidgetTextContrast(on: textBackground))
                            }
                        }
                        Spacer(minLength: 0)
                        if let lastUpdatedLabel = entry.extendedData?.lastUpdatedLabel {
                            Text(lastUpdatedLabel)
                                .truncationMode(.head)
                                .font(.system(size: 10.dynamicSize()))
                                .minimumScaleFactor(0.1)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    Spacer(minLength: 0)
                    HStack(alignment: .lastTextBaseline, spacing: 0) {
                        Text(route.routeNumber)
                            .font(.system(size: 17.dynamicSize(), weight: .bold))
                            .minimumScaleFactor(0.1)
                            .lineLimit(1)
                        Text(" ").font(.system(size: 14.dynamicSize(), weight: .bold))
                        HStack(alignment: .lastTextBaseline, spacing: 0) {
                            if let prependTo = route.prependTo {
                                Text(prependTo).font(.system(size: 10.dynamicSize()))
                            }
                            widgetDestinationText(entry.extendedData?.resolvedDestName ?? route.dest, operatorName: route.co, size: 14.dynamicSize())
                                .minimumScaleFactor(0.1)
                            Spacer(minLength: 5)
                            let secondLine = route.secondLine ?? ((entry.extendedData?.resolvedStopName ?? "") + (entry.extendedData?.closestStopLabel ?? ""))
                            Text(secondLine)
                                .font(.system(size: 12.dynamicSize()))
                                .minimumScaleFactor(0.1)
                                .multilineTextAlignment(.leading)
                                .lineLimit(2)
                        }
                    }
                    if let etaLines = etaLines {
                        Spacer(minLength: 0)
                        HStack(alignment: .center, spacing: 10) {
                            if etaLines.count == 1 {
                                Spacer(minLength: 0)
                            }
                            ForEach(etaLines.indices, id: \.self) { index in
                                let etaLine = etaLines[index]
                                if let date = etaLine.date {
                                    Text(date.toFormattedDate())
                                        .font(.system(size: 21.dynamicSize(), weight: index == 0 && entry.extendedData?.hasServices == true ? .bold : .regular))
                                        .foregroundColor(entry.extendedData?.hasServices == true ? .primary :
                                                (colorScheme == .light ? Color.black : Color.white).withWidgetTextContrast(on: textBackground, opacity: 0.5))
                                        .minimumScaleFactor(0.2)
                                        .lineLimit(1)
                                } else {
                                    Text(etaLine.text ?? "")
                                        .font(.system(size: 21.dynamicSize(), weight: index == 0 && entry.extendedData?.hasServices == true ? .bold : .regular))
                                        .foregroundColor(entry.extendedData?.hasServices == true ? .primary :
                                                (colorScheme == .light ? Color.black : Color.white).withWidgetTextContrast(on: textBackground, opacity: 0.5))
                                        .minimumScaleFactor(0.1)
                                        .lineLimit(1)
                                }
                                if index != etaLines.count - 1 {
                                    Spacer(minLength: 0)
                                }
                            }
                            if etaLines.count == 1 {
                                Spacer(minLength: 0)
                            }
                        }
                        .padding(.horizontal, 5)
                        .background {
                            RoundedRectangle(cornerSize: CGSize(width: 10, height: 10))
                                .fill(colorScheme == .light ? .white : .black)
                                .frame(maxWidth: .infinity)
                        }
                        .padding(.vertical, 2)
                        .frame(maxWidth: .infinity)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .containerBackground(LinearGradient(gradient: Gradient(colors: backgroundColors), startPoint: .leading, endPoint: .trailing), for: .widget)
                .widgetURL(URL(string: route.deeplink))
            } else {
                VStack(alignment: .center, spacing: 0) {
                    Text("Please recreate widget")
                        .font(.system(size: 14.dynamicSize()))
                        .multilineTextAlignment(.center)
                    Text("London Transport ETA")
                        .font(.system(size: 10.dynamicSize()))
                        .multilineTextAlignment(.center)
                        .padding(.top)
                }
                .containerBackground(.fill.tertiary, for: .widget)
            }
        }
    }
}

struct FavouriteRoutesWidgetWatchExtension: Widget {
    let kind: String = "FavouriteRoutesWidgetWatchExtension"

    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: kind, intent: ConfigurationAppIntent.self, provider: Provider()) { entry in
            FavouriteRoutesWidgetWatchExtensionEntryView(entry: entry)
        }
        .configurationDisplayName("widget.name")
        .description("widget.description")
        .supportedFamilies([.accessoryRectangular])
    }
}
