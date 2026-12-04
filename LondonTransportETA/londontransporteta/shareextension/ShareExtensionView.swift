//
//  ShareExtensionView.swift
//  ShareExtension
//
//  Created by LOOHP on 21/01/2024.
//

import SwiftUI
import WatchConnectivity

struct ShareExtensionView: View {
    
    @State private var url: String
    
    init(url: String) {
        self.url = url
    }
    
    var body: some View {
        VStack(alignment: .leading, spacing: 40) {
            VStack(alignment: .center) {
                Text("London Transport ETA")
                    .multilineTextAlignment(.center)
                    .font(.title.bold())
                Link(destination: URL(string: "https://loohpjames.com")!, label: {
                    Text("@LoohpJames")
                        .foregroundColor(.black)
                        .multilineTextAlignment(.center)
                        .font(.subheadline)
                })
            }
            .frame(maxWidth: .infinity)
            Link(destination: URL(string: "https://app.londontransporteta.co.uk/shared?url=\(url)")!, label: {
                Text("Open Route")
                    .frame(maxWidth: .infinity)
            })
            .environment(\.openURL, OpenURLAction { url in
                close()
                return .systemAction(url)
            })
            Button(action: {
                close()
            }) {
                Text("Close")
            }
            .frame(maxWidth: .infinity)
        }
        .frame(maxWidth: .infinity)
        .padding()
    }
    
    func close() {
        NotificationCenter.default.post(name: NSNotification.Name("close"), object: nil)
    }
}
