//
//  SwiftUiChildPresenterView.swift
//  recipesIosApp
//
//  Created by Wang, Jessalyn on 11/23/25.
//

import RecipesApp
import SwiftUI

extension ChildModel: PresenterViewModel {
    func makeViewRenderer() -> some View {
        SwiftUiChildPresenterView(model: self)
    }
}

struct SwiftUiChildPresenterView: View {
    var model: ChildModel

    var body: some View {
        Text("Index: \(model.index)")
            .font(.system(size: 36))
        Text("Counter: \(model.counter)")
            .font(.system(size: 36))
        Button(action: { model.addPeer() }) {
            Text("Add peer")
        }
        .buttonStyle(.borderedProminent)
    }
}
