package software.ralf.app.platform.presenter.compose

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import app.cash.molecule.RecompositionMode
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import software.ralf.app.platform.presenter.BaseModel

@OptIn(ExperimentalCoroutinesApi::class)
class PresenterRecompositionTest {

  @Test
  fun `presenters on different schedulers can process snapshot changes independently`() {
    repeat(2) {
      val scheduler = TestCoroutineScheduler()
      val scope =
        ComposePresenterScope(
          coroutineScope = CoroutineScope(StandardTestDispatcher(scheduler)),
          recompositionMode = RecompositionMode.Immediate,
        )
      try {
        val state = mutableIntStateOf(1)
        val presenter =
          scope.launchComposePresenter(
            presenter = ComposePresenter<Unit, Model> { Model(state.intValue) },
            input = Unit,
          )
        scheduler.runCurrent()
        state.intValue = 2
        scheduler.runCurrent()
        assertThat(presenter.model.value).isEqualTo(Model(2))
      } finally {
        scope.cancel()
        scheduler.runCurrent()
      }
    }
  }

  @Test
  fun `context clock publishes the first model inline and waits for a frame for updates`() =
    runTest {
      val clock = BroadcastFrameClock()
      val input = MutableStateFlow(1)
      val presenter =
        composePresenterScope(clock)
          .coroutineScope
          .launchComposePresenter(
            presenter = ComposePresenter<Int, Model> { Model(it) },
            input = input,
            recompositionMode = RecompositionMode.ContextClock,
          )

      assertThat(presenter.model.value).isEqualTo(Model(1))
      runCurrent()
      input.value = 2
      runCurrent()
      assertThat(presenter.model.value).isEqualTo(Model(1))

      clock.sendFrame(1L)
      runCurrent()
      assertThat(presenter.model.value).isEqualTo(Model(2))
    }

  @Test
  fun `immediate mode ignores an inherited clock and disposes the presenter on cancellation`() =
    runTest {
      val scope = composePresenterScope(BroadcastFrameClock())
      val input = MutableStateFlow(1)
      var disposals = 0
      val presenter =
        scope.launchComposePresenter(
          presenter =
            ComposePresenter<Int, Model> {
              DisposableEffect(Unit) { onDispose { disposals++ } }
              Model(it)
            },
          input = input,
        )

      input.value = 2
      runCurrent()
      assertThat(presenter.model.value).isEqualTo(Model(2))
      assertThat(disposals).isEqualTo(0)

      scope.cancel()
      runCurrent()
      input.value = 3
      runCurrent()
      assertThat(disposals).isEqualTo(1)
      assertThat(presenter.model.value).isEqualTo(Model(2))
    }

  private data class Model(val value: Int) : BaseModel
}
