//
//  AppPlatform+Extensions.swift
//  recipesIosApp
//
//  Created by Wang, Jessalyn on 11/24/25.
//

import RecipesApp
import SwiftUI

@MainActor func viewRenderer(for model: RecipeModel) -> AnyView {
    guard let viewModel = model as? any PresenterViewModel else {
        assertionFailure("Model \(model) does not conform to PresenterViewModel")
        return AnyView(Text("Missing renderer for \(model)"))
    }

    return AnyView(viewModel.makeViewRenderer())
}
