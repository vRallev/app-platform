package software.ralf.app.platform.gradle.buildsrc

import com.android.build.api.dsl.KotlinMultiplatformAndroidHostTestCompilation
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import software.ralf.app.platform.gradle.buildsrc.App.Companion.app
import software.ralf.app.platform.gradle.buildsrc.App.Companion.appOrNull
import software.ralf.app.platform.gradle.buildsrc.KmpPlugin.Companion.kmpExtension

internal sealed interface Platform {
  val unitTestTaskName: String?

  fun configurePlatform()

  fun configureCoroutines() = Unit

  fun configureCompose() = Unit

  abstract class Native : Platform {
    protected abstract val project: Project
    abstract val target: KotlinNativeTarget

    override fun configurePlatform() {
      target.compilations.named("main").configure { compilation ->
        compilation.compileTaskProvider.configure { task ->
          task.compilerOptions.moduleName.set(project.klibModuleName)
        }
      }
    }
  }

  abstract class Ios : Native() {

    override fun configurePlatform() {
      super.configurePlatform()

      val minimumIosDeploymentTarget =
        project.libs.findVersion("ios.deploymentTarget").get().requiredVersion

      target.binaries.configureEach { binary ->
        binary.linkTaskProvider.configure { task ->
          task.toolOptions.freeCompilerArgs.add(
            "-Xoverride-konan-properties=minVersion.ios=$minimumIosDeploymentTarget",
          )
        }
      }

      // The iOS app links the library produced by Swift export.
      if (project.path == project.appOrNull?.iosAppProjectPath) {
        // Kotlin generates the entire Swift export bridge, including unchecked casts.
        target.compilations
          .named { it == "swiftExportMain" }
          .configureEach { compilation ->
            compilation.compileTaskProvider.configure { task ->
              task.compilerOptions.allWarningsAsErrors.set(false)
            }
          }
        return
      }

      target.binaries.framework {
        val appFramework = project.appOrNull?.takeIf { project.path == it.appFrameworkProjectPath }

        baseName =
          if (appFramework != null) {
            appFramework.iosFrameworkName
          } else {
            project.safePathString.capitalize()
          }
        isStatic = appFramework != null

        if (appFramework != null) {
          project.allExportedDependencies().forEach { dependency -> export(dependency) }
        }
      }
    }
  }

  private class AndroidPlatform(private val project: Project) : Platform {

    override val unitTestTaskName: String = "testAndroidHostTest"

    override fun configurePlatform() {
      project.androidKmpTarget.compilerOptions { jvmTarget.set(project.javaTarget) }
      project.androidKmpTarget.compilations
        .withType(KotlinMultiplatformAndroidHostTestCompilation::class.java)
        .configureEach { compilation ->
          compilation.compileTaskProvider.configure {
            it.compilerOptions.jvmTarget.set(project.testJvmTarget)
          }
        }
    }
  }

  class DesktopPlatform(private val project: Project) : Platform {

    override val unitTestTaskName: String = "desktopTest"

    override fun configurePlatform() {
      val desktop = project.kmpExtension.jvm("desktop")
      desktop.compilerOptions { jvmTarget.set(project.javaTarget) }
      desktop.compilations.named("test").configure { compilation ->
        compilation.compileTaskProvider.configure {
          it.compilerOptions.jvmTarget.set(project.testJvmTarget)
        }
        compilation.compileJavaTaskProvider?.configure { it.targetJava(project.testJavaVersion) }
      }

      with(project.extensions.getByType(JavaPluginExtension::class.java)) {
        sourceCompatibility = project.javaVersion
        targetCompatibility = project.javaVersion
      }
    }

    override fun configureCoroutines() {
      project.kmpExtension.sourceSets.getByName("desktopMain").dependencies {
        implementation(project.libs.findLibrary("coroutines.swing").get().get().toString())
      }
    }

    override fun configureCompose() {
      val composeVersion = project.libs.findVersion("compose.multiplatform").get().requiredVersion

      project.kmpExtension.sourceSets.getByName("desktopMain").dependencies {
        implementation(
          "org.jetbrains.compose.desktop:desktop-jvm-${currentOsTarget()}:$composeVersion",
        )
      }

      project.kmpExtension.sourceSets.getByName("desktopTest").dependencies {
        implementation("org.jetbrains.compose.ui:ui-test-junit4:$composeVersion")
        implementation(
          "org.jetbrains.compose.desktop:desktop-jvm-${currentOsTarget()}:$composeVersion",
        )
      }
    }

    private fun currentOsTarget(): String {
      val os = System.getProperty("os.name").lowercase()
      val arch = System.getProperty("os.arch").lowercase()
      return when {
        os.contains("mac") || os.contains("darwin") ->
          if (arch.contains("aarch64") || arch.contains("arm")) "macos-arm64" else "macos-x64"
        os.contains("win") ->
          if (arch.contains("aarch64") || arch.contains("arm")) "windows-arm64" else "windows-x64"
        else -> if (arch.contains("aarch64") || arch.contains("arm")) "linux-arm64" else "linux-x64"
      }
    }
  }

  private abstract class Linux : Native() {

    override fun configurePlatform() {
      super.configurePlatform()

      target.binaries { sharedLib { baseName = project.safePathString.capitalize() } }
    }
  }

  private class LinuxArm64(override val project: Project) : Linux() {
    // Tests aren't supported, because the KMP Gradle plugin doesn't generate the Gradle tasks.
    override val unitTestTaskName: String? = null

    override val target: KotlinNativeTarget by lazy { project.kmpExtension.linuxArm64() }
  }

  private class LinuxX64(override val project: Project) : Linux() {
    override val unitTestTaskName = "linuxX64Test"

    override val target: KotlinNativeTarget by lazy { project.kmpExtension.linuxX64() }
  }

  private class IosSimulatorArm64(override val project: Project) : Ios() {

    override val unitTestTaskName: String = "iosSimulatorArm64Test"

    override val target: KotlinNativeTarget by lazy { project.kmpExtension.iosSimulatorArm64() }
  }

  private class IosArm64(override val project: Project) : Ios() {

    override val unitTestTaskName: String? = null

    override val target: KotlinNativeTarget by lazy { project.kmpExtension.iosArm64() }
  }

  private class Wasm(private val project: Project) : Platform {
    override val unitTestTaskName: String = "wasmJsTest"

    override fun configurePlatform() {
      @Suppress("OPT_IN_USAGE")
      project.kmpExtension.wasmJs {
        browser { outputModuleName.set(project.safePathString) }

        compilations.named("main").configure { compilation ->
          compilation.compileTaskProvider.configure { task ->
            task.compilerOptions.freeCompilerArgs.add("-Xir-module-name=${project.klibModuleName}")
          }
        }
      }

      project.plugins.withId(Plugins.COMPOSE_MULTIPLATFORM) {
        @Suppress("OPT_IN_USAGE") project.kmpExtension.wasmJs { binaries.executable() }
      }
    }
  }

  companion object {

    // ABI validation merges Wasm and native dumps, which must share a Klib module name.
    private val Project.klibModuleName: String
      get() = "app-platform:$safePathString"

    private val projectsUsingCompose =
      setOf(
        ":presenter-backstack-nav3:public",
        ":presenter-backstack-nav3:testing",
        ":renderer-compose-multiplatform:public",
        ":robot-compose-multiplatform:public",
      ) + App.entries.map { it.rootProjectPath }

    fun Project.allPlatforms(): Set<Platform> = buildSet {
      val app = appOrNull

      if (path == app?.desktopAppProjectPath) {
        add(DesktopPlatform(project = this@allPlatforms))
        return@buildSet
      }
      if (path == app?.iosAppProjectPath) {
        add(IosSimulatorArm64(project = this@allPlatforms))
        add(IosArm64(project = this@allPlatforms))
        return@buildSet
      }
      if (path == app?.webAppProjectPath) {
        add(Wasm(project = this@allPlatforms))
        return@buildSet
      }

      // Always add Android. It's our most important platform and buildable in all
      // environments (locally and CI)
      add(AndroidPlatform(project = this@allPlatforms))

      // Android-only modules have "android" in their name and don't need other
      // platforms.
      if ("android" !in path.lowercase()) {
        add(DesktopPlatform(project = this@allPlatforms))

        add(IosSimulatorArm64(project = this@allPlatforms))
        add(IosArm64(project = this@allPlatforms))

        add(Wasm(project = this@allPlatforms))

        // Compose Multiplatform does not support Linux, so exclude these modules.
        if (projectsUsingCompose.none { path.startsWith(it) }) {
          add(LinuxArm64(project = this@allPlatforms))
          add(LinuxX64(project = this@allPlatforms))
        }
      }
    }
  }
}
