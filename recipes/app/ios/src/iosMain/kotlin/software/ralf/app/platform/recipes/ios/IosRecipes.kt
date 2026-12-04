package software.ralf.app.platform.recipes.ios

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import software.ralf.app.platform.presenter.compose.launchComposePresenter
import software.ralf.app.platform.recipes.DemoApplication
import software.ralf.app.platform.recipes.createIosAppComponent
import software.ralf.app.platform.recipes.mainViewController

/** Entry points for the Compose and SwiftUI recipes in the iOS app. */
class IosRecipes(application: UIApplication) {
  private val demoApplication =
    DemoApplication().apply {
      create(createIosAppComponent(application = application, rootScopeProvider = this))
    }

  /** Creates the controller for the Compose recipes. */
  fun composeViewController(): UIViewController = mainViewController(demoApplication)

  /** Runs the home presenter until the SwiftUI view stops collecting its models. */
  fun homeModels(): Flow<HomeModel> = flow {
    val component = demoApplication.appComponent
    val scope = component.composePresenterScopeFactory.createComposePresenterScope()
    try {
      emitAll(
        scope
          .launchComposePresenter(presenter = component.swiftUiHomePresenter, input = Unit)
          .model,
      )
    } finally {
      scope.cancel()
    }
  }
    .flowOn(Dispatchers.Main.immediate)
}
