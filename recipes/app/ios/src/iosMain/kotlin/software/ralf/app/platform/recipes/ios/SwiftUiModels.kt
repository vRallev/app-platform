package software.ralf.app.platform.recipes.ios

import software.ralf.app.platform.presenter.BaseModel
import software.ralf.app.platform.recipes.swiftui.SwiftUiChildPresenter
import software.ralf.app.platform.recipes.swiftui.SwiftUiHomePresenter

/** Common type of the models in the navigation backstack. */
typealias RecipeModel = BaseModel

/** Home presenter model collected by SwiftUI. */
typealias HomeModel = SwiftUiHomePresenter.Model

/** Child presenter model rendered by SwiftUI. */
typealias ChildModel = SwiftUiChildPresenter.Model

/** Applies a change from the SwiftUI navigation stack. */
fun HomeModel.updateBackstack(indices: List<Int>) {
  onEvent(SwiftUiHomePresenter.Event.BackstackModificationEvent(indices))
}

/** Pushes another child presenter onto the navigation stack. */
fun ChildModel.addPeer() {
  onEvent(SwiftUiChildPresenter.Event.AddPeer)
}
