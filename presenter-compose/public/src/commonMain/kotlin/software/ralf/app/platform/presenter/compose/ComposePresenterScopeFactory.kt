package software.ralf.app.platform.presenter.compose

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope

/** Creates new [ComposePresenterScope] instances. */
public interface ComposePresenterScopeFactory {

  /**
   * Creates a new [ComposePresenterScope]. Once the returned scope is not needed anymore, you must
   * call [ComposePresenterScope.cancel] to avoid memory leaks.
   */
  public fun createComposePresenterScope(): ComposePresenterScope

  /**
   * Wraps [coroutineScope] in a [ComposePresenterScope] with platform defaults. Use
   * [coroutineContext] to add or override context elements.
   */
  public fun createComposePresenterScopeFromCoroutineScope(
    coroutineScope: CoroutineScope,
    coroutineContext: CoroutineContext = EmptyCoroutineContext,
  ): ComposePresenterScope
}
