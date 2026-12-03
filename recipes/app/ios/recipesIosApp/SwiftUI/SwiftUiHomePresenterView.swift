//
//  SwiftUiHomePresenterView.swift
//  recipesIosApp
//
//  Created by Wang, Jessalyn on 11/24/25.
//

import RecipesApp
import SwiftUI

extension HomeModel: PresenterViewModel {

    func makeViewRenderer() -> some View {
        SwiftUiHomePresenterView(model: self)
    }
}

// Creates a binding for the workflow presenter model backstack so we can provide it to
// NavigationStack. The backstack is indexed here as the type of the Binding needs to be hashable.
// HomeModel accepts a modified list of indices
extension HomeModel {
    func pathBinding() -> Binding<[Int]> {
        .init {
            // drop the first value of the backstack from the path because that should be the root view
            Array(self.modelBackstack.indices.dropFirst())
        } set: { modifiedIndices in

            // the resulting backstack indices the presenter should compute on is the first index (0) that was
            // dropped as well as the remaining indices post modification
            let indicesBackstack = [0] + modifiedIndices.map(Int32.init)

            self.updateBackstack(indices: indicesBackstack)
        }
    }
}

struct SwiftUiHomePresenterView: View {
    var model: HomeModel

    var body: some View {
        NavigationStack(path: model.pathBinding()) {
            viewRenderer(for: model.modelBackstack[0])
                .navigationDestination(for: Int.self) { index in
                    viewRenderer(for: model.modelBackstack[index])
                }
        }
    }
}
