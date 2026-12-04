//
//  WatchRailDiagramUtils.swift
//  LondonTransportETA Watch App
//
//  Created by LOOHP on 25/12/2023.
//

import SwiftUI
import shared

private extension GraphicsContext {
    func stroke(_ path: Path, with shading: Shading, style: StrokeStyle, outlineMode: Bool, outlineWidth: CGFloat) {
        stroke(path, with: shading, style: style)
        if outlineMode {
            stroke(path, with: .color(.black), style: StrokeStyle(
                lineWidth: style.lineWidth - outlineWidth,
                lineCap: style.lineCap,
                lineJoin: style.lineJoin,
                miterLimit: style.miterLimit,
                dash: style.dash,
                dashPhase: style.dashPhase
            ))
        }
    }
}

func LondonRailLineSection(appContext: AppContext, row: LondonRailDiagramRow, lineColor: Color, ambientMode: Bool, selected: Bool) -> some View {
    Canvas { context, size in
        let lineWidth = 4.5.scaled(appContext, true)
        let drawing = row.layout(
            width: Float(size.width), height: Float(size.height),
            laneInset: Float(7.0.scaled(appContext, true)), lineWidth: Float(lineWidth), continuationOnly: false
        )
        let dash: [CGFloat] = [(7.0).scaled(appContext, true), (3.5).scaled(appContext, true)]
        for track in drawing.strokes {
            let path = Path { path in
                path.move(to: CGPoint(x: CGFloat(track.startX), y: CGFloat(track.startY)))
                if let turn = track.turn {
                    let center = CGPoint(x: CGFloat(turn.centerX), y: CGFloat(turn.centerY))
                    path.addLine(to: CGPoint(x: center.x, y: CGFloat(track.startY)))
                    path.addRelativeArc(
                        center: center, radius: CGFloat(turn.radius),
                        startAngle: .degrees(Double(turn.startAngle)), delta: .degrees(Double(turn.sweepAngle))
                    )
                }
                path.addLine(to: CGPoint(x: CGFloat(track.endX), y: CGFloat(track.endY)))
            }
            context.stroke(
                path, with: .color(lineColor), style: StrokeStyle(lineWidth: lineWidth, dash: track.dashed ? dash : []),
                outlineMode: ambientMode, outlineWidth: lineWidth * 0.6
            )
        }
        func marker(_ radius: CGFloat) -> Path {
            Path(roundedRect: CGRect(
                x: CGFloat(drawing.stationX) - radius, y: CGFloat(drawing.stationY) - radius,
                width: 2 * radius + CGFloat(drawing.stationWidthExpansion), height: 2 * radius
            ), cornerRadius: radius)
        }
        let outline = LondonRailDiagramKt.londonRailWatchColor(argb: 0xFF003180).asColor()
        context.fill(marker(5.5.scaled(appContext, true)), with: .color(outline))
        context.fill(marker(3.75.scaled(appContext, true)), with: .color(ambientMode ? .black : selected ? .yellow : .white))
    }
}
