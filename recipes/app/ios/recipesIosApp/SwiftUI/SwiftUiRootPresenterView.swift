//
//  SwiftUiRootPresenterView.swift
//  recipesIosApp
//
//  Created by Wang, Jessalyn on 11/23/25.
//

import KotlinCoroutineSupport
import RecipesApp
import SwiftUI

struct SwiftUiRootPresenterView: View {
    let recipes: IosRecipes
    @State private var model: HomeModel?

    var body: some View {
        ZStack {
            if let model {
                model.makeViewRenderer()
            }
        }
        .task {
            do {
                for try await model in recipes.homeModels().asAsyncSequence() {
                    self.model = model
                }
            } catch {
                if !Task.isCancelled {
                    fatalError("View model error: \(error)")
                }
            }
        }
    }
}
