package software.ralf.app.platform.gradle

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import assertk.assertions.messageContains
import kotlin.test.Test
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.plugins.BasePluginExtension
import org.gradle.api.provider.Property
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.gradle.testfixtures.ProjectBuilder
import software.ralf.app.platform.gradle.AppPlatformExtension.Companion.appPlatform
import software.ralf.app.platform.gradle.ModuleStructureDependencyCheckTask.Companion.registerModuleStructureDependencyCheckTask

class ModuleStructurePluginTest {

  @Test
  fun `Gradle defaults archive names to the project name`() {
    val project = createImplModule()

    project.plugins.apply("base")

    assertThat(project.archivesName.get()).isEqualTo("impl")
  }

  @Test
  fun `module structure derives archive names from artifact IDs`() {
    val project = createImplModule()
    project.plugins.apply("base")

    project.appPlatform.enableModuleStructure(true)

    assertThat(project.archivesName.get()).isEqualTo("library-impl")
  }

  @Test
  fun `module structure preserves archive names configured before it is enabled`() {
    val project = createImplModule()
    project.plugins.apply("base")
    project.archivesName.set("custom-archive")

    project.appPlatform.enableModuleStructure(true)

    assertThat(project.archivesName.get()).isEqualTo("custom-archive")
  }

  @Test
  fun `module structure allows archive names to be configured after it is enabled`() {
    val project = createImplModule()
    project.plugins.apply("base")
    project.appPlatform.enableModuleStructure(true)

    project.archivesName.set("custom-archive")

    assertThat(project.archivesName.get()).isEqualTo("custom-archive")
  }

  @Test
  fun `module structure configures archive names when the base plugin is applied later`() {
    val project = createImplModule()
    project.appPlatform.enableModuleStructure(true)

    project.plugins.apply("base")

    assertThat(project.archivesName.get()).isEqualTo("library-impl")
  }

  @Test
  fun `module structure dependency checks are enabled by default`() {
    val project = createImplModule()

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val task = project.dependencyCheckTask()
    assertThat(task.enabled).isTrue()
    assertThat(task.onlyIf.isSatisfiedBy(task)).isTrue()
    project.assertHasPublicModuleDependency()
  }

  @Test
  fun `module structure can be enabled from a Kotlin plugin callback`() {
    val project = createImplModule()

    project.plugins.withId(PluginIds.KOTLIN_JVM) {
      project.appPlatform.enableModuleStructure(true)
    }
    project.evaluate()

    val task = project.dependencyCheckTask()
    assertThat(task.enabled).isTrue()
    assertThat(task.onlyIf.isSatisfiedBy(task)).isTrue()
    project.assertHasPublicModuleDependency()
  }

  @Test
  fun `disabled dependency checks are skipped and default module dependencies remain`() {
    val project = createImplModule()
    project.dependencies.add("compileClasspath", "com.example:forbidden-impl:1.0")

    project.appPlatform.enableModuleStructure(
      Action { options -> options.enableDependencyCheck(false) },
    )
    project.evaluate()

    val task = project.dependencyCheckTask()
    assertThat(project.tasks.names).contains("checkModuleStructureDependenciesJvm")
    assertThat(project.tasks.names).contains("checkModuleStructureDependencies")
    assertThat(task.onlyIf.isSatisfiedBy(task)).isFalse()
    project.assertHasPublicModuleDependency()
  }

  @Test
  fun `dependency checks can be disabled after module structure was enabled`() {
    val project = createImplModule()

    project.appPlatform.enableModuleStructure(true)
    project.appPlatform.enableModuleStructure(
      Action { options -> options.enableDependencyCheck(false) },
    )
    project.evaluate()

    val task = project.dependencyCheckTask()
    assertThat(project.tasks.names).contains("checkModuleStructureDependenciesJvm")
    assertThat(project.tasks.names).contains("checkModuleStructureDependencies")
    assertThat(task.onlyIf.isSatisfiedBy(task)).isFalse()
    project.assertHasPublicModuleDependency()
  }

  @Test
  fun `JVM test dependency checks can be disabled independently`() {
    val project = createImplModule()
    project.plugins.apply("java-test-fixtures")

    project.appPlatform.enableModuleStructure(
      Action { options -> options.enableTestDependencyCheck(false) },
    )
    project.evaluate()

    val mainTask = project.dependencyCheckTask()
    val testTask = project.testDependencyCheckTask()
    val testFixturesTask = project.testFixturesDependencyCheckTask()
    assertThat(mainTask.onlyIf.isSatisfiedBy(mainTask)).isTrue()
    assertThat(testTask.onlyIf.isSatisfiedBy(testTask)).isFalse()
    assertThat(testFixturesTask.onlyIf.isSatisfiedBy(testFixturesTask)).isTrue()
  }

  @Test
  fun `the lifecycle check task depends on module structure checks`() {
    val project = createImplModule()
    project.plugins.apply(LifecycleBasePlugin::class.java)

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val checkTask = project.tasks.named(LifecycleBasePlugin.CHECK_TASK_NAME).get()
    val moduleStructureCheckTask = project.tasks.named("checkModuleStructureDependencies").get()

    assertThat(checkTask.taskDependencies.getDependencies(checkTask))
      .contains(moduleStructureCheckTask)
    project.assertHasPublicModuleDependency()
  }

  @Test
  fun `JVM checks runtime-only dependencies in main, tests and test fixtures`() {
    val project = createImplModule()
    project.plugins.apply("java-test-fixtures")
    project.dependencies.add("runtimeOnly", "com.example:main-impl:1.0")
    project.dependencies.add("testRuntimeOnly", "com.example:test-impl:1.0")
    project.dependencies.add("testFixturesRuntimeOnly", "com.example:fixtures-impl:1.0")

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    assertFailure { project.dependencyCheckTask().checkDependencies() }
      .messageContains("com.example:main-impl:1.0")
    assertFailure { project.testDependencyCheckTask().checkDependencies() }
      .messageContains("com.example:test-impl:1.0")
    assertFailure { project.testFixturesDependencyCheckTask().checkDependencies() }
      .messageContains("com.example:fixtures-impl:1.0")
  }

  @Test
  fun `test compilation cannot depend on an impl module`() {
    val project = createImplModule()
    project.createLibrary("other-library", "impl")
    project.dependencies.add("testImplementation", project.project(":other-library:impl"))

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val task = project.testDependencyCheckTask()
    assertFailure { task.checkDependencies() }.isInstanceOf<GradleException>()
  }

  @Test
  fun `public test compilation cannot depend on an impl module`() {
    val project = createPublicModule()
    project.createLibrary("other-library", "impl")
    project.dependencies.add("testImplementation", project.project(":other-library:impl"))

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val task = project.testDependencyCheckTask()
    assertFailure { task.checkDependencies() }.isInstanceOf<GradleException>()
  }

  @Test
  fun `test compilation can depend on test-only modules`() {
    val project = createImplModule()
    project.createLibrary("other-library", "testing", "public-robots")
    project.dependencies.add("testImplementation", project.project(":library:impl"))
    project.dependencies.add("testImplementation", project.project(":other-library:testing"))
    project.dependencies.add("testImplementation", project.project(":other-library:public-robots"))
    project.dependencies.add(
      "testImplementation",
      "org.jetbrains.kotlin:kotlin-compiler-internal-test-framework:2.4.20",
    )

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    project.testDependencyCheckTask().checkDependencies()
  }

  @Test
  fun `multiplatform checks runtime-only dependencies inherited from commonMain`() {
    val project = createModule(name = "impl")
    project.createLibrary("other-library", "impl")
    project.plugins.apply(PluginIds.KOTLIN_MULTIPLATFORM)
    project.kmpExtension.jvm()
    project.plugins.apply(AppPlatformPlugin::class.java)
    project.dependencies.add("commonMainRuntimeOnly", project.project(":other-library:impl"))

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    assertFailure { project.dependencyCheckTask().checkDependencies() }
      .messageContains(":other-library:impl")
  }

  @Test
  fun `multiplatform test compilation cannot depend on an impl module`() {
    val project = createModule(name = "impl")
    project.createLibrary("other-library", "impl")
    project.plugins.apply(PluginIds.KOTLIN_MULTIPLATFORM)
    project.kmpExtension.jvm()
    project.plugins.apply(AppPlatformPlugin::class.java)
    project.dependencies.add(
      "commonTestImplementation",
      project.project(":other-library:impl"),
    )

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val task =
      project.tasks
        .named(
          "checkModuleStructureDependenciesJvmTest",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    assertThat(task.testCompilation.get()).isTrue()
    assertFailure { task.checkDependencies() }.isInstanceOf<GradleException>()
  }

  @Test
  fun `desktop tests cannot declare another library's implementation robots`() {
    val project = createModule(name = "impl")
    project.createLibrary("podcast", "impl-robots")

    val task = project.desktopTestWithDependency(project.project(":podcast:impl-robots"))
    assertFailure { task.checkDependencies() }
      .isInstanceOf<GradleException>()
      .messageContains(":podcast:impl-robots")
  }

  @Test
  fun `desktop tests can use a legacy module that depends on another library's impl`() {
    val project = createModule(name = "impl")
    project.createLibrary("other-library", "impl")
    val impl = project.project(":other-library:impl")
    impl.plugins.apply("java-library")
    val legacy = ProjectBuilder.builder().withName("legacy").withParent(project.rootProject).build()
    legacy.plugins.apply("java-library")
    legacy.dependencies.add("api", impl)

    project.desktopTestWithDependency(legacy).checkDependencies()
  }

  @Test
  fun `multiplatform app tests can depend on testing and implementation robot modules`() {
    val project = createModule(name = "app")
    project.createLibrary("other-library", "testing", "impl-robots")
    project.plugins.apply(PluginIds.KOTLIN_MULTIPLATFORM)
    project.kmpExtension.jvm()
    project.plugins.apply(AppPlatformPlugin::class.java)
    project.dependencies.add(
      "commonTestImplementation",
      project.project(":other-library:testing"),
    )
    project.dependencies.add(
      "commonTestImplementation",
      project.project(":other-library:impl-robots"),
    )

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val task =
      project.tasks
        .named(
          "checkModuleStructureDependenciesJvmTest",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    assertThat(task.testCompilation.get()).isTrue()
    task.checkDependencies()
  }

  @Test
  fun `multiplatform test dependency checks can be disabled independently`() {
    val project = createModule(name = "impl")
    project.plugins.apply(PluginIds.KOTLIN_MULTIPLATFORM)
    project.kmpExtension.jvm()
    project.plugins.apply(AppPlatformPlugin::class.java)

    project.appPlatform.enableModuleStructure(
      Action { options -> options.enableTestDependencyCheck(false) },
    )
    project.evaluate()

    val mainTask =
      project.tasks
        .named(
          "checkModuleStructureDependenciesJvm",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    val testTask =
      project.tasks
        .named(
          "checkModuleStructureDependenciesJvmTest",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    assertThat(mainTask.onlyIf.isSatisfiedBy(mainTask)).isTrue()
    assertThat(testTask.onlyIf.isSatisfiedBy(testTask)).isFalse()
  }

  @Test
  fun `Android debugRuntimeOnly cannot depend on another library's impl`() {
    val project = createModule(name = "impl")
    project.createLibrary("other-library", "impl")
    project.plugins.apply(AppPlatformPlugin::class.java)
    project.appPlatform.moduleStructureOptions().allowLibraryImplToImplDependencies(true)
    project.registerModuleStructureDependencyCheckTask()
    project.plugins.apply(PluginIds.ANDROID_LIBRARY)
    project.dependencies.add("debugRuntimeOnly", project.project(":other-library:impl"))

    val task =
      project.tasks
        .named(
          "checkModuleStructureDependenciesAndroidDebug",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    assertFailure { task.checkDependencies() }
      .isInstanceOf<GradleException>()
      .messageContains(":other-library:impl")
  }

  @Test
  fun `Android test compilation cannot depend on an impl module`() {
    val project = createModule(name = "impl")
    project.createLibrary("other-library", "impl")
    project.plugins.apply(AppPlatformPlugin::class.java)
    project.registerModuleStructureDependencyCheckTask()
    project.plugins.apply(PluginIds.ANDROID_LIBRARY)
    project.dependencies.add("testImplementation", project.project(":other-library:impl"))

    val task =
      project.tasks
        .named(
          "checkModuleStructureDependenciesAndroidDebugUnitTest",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    assertThat(task.testCompilation.get()).isTrue()
    assertFailure { task.checkDependencies() }.isInstanceOf<GradleException>()
  }

  @Test
  fun `Android test dependency checks can be disabled independently`() {
    val project = createModule(name = "impl")
    project.plugins.apply(AppPlatformPlugin::class.java)
    project.appPlatform.moduleStructureOptions().enableTestDependencyCheck(false)
    project.registerModuleStructureDependencyCheckTask()
    project.plugins.apply(PluginIds.ANDROID_LIBRARY)

    val mainTask =
      project.tasks
        .named(
          "checkModuleStructureDependenciesAndroidDebug",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    val testTask =
      project.tasks
        .named(
          "checkModuleStructureDependenciesAndroidDebugUnitTest",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    assertThat(mainTask.onlyIf.isSatisfiedBy(mainTask)).isTrue()
    assertThat(testTask.onlyIf.isSatisfiedBy(testTask)).isFalse()
  }

  @Test
  fun `test fixture checks are included in module structure checks`() {
    val project = createPublicModule()
    project.plugins.apply("java-test-fixtures")

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val moduleStructureCheckTask = project.tasks.named("checkModuleStructureDependencies").get()
    val testFixturesCheckTask = project.testFixturesDependencyCheckTask()

    assertThat(moduleStructureCheckTask.taskDependencies.getDependencies(moduleStructureCheckTask))
      .contains(testFixturesCheckTask)
  }

  @Test
  fun `public test fixtures cannot depend on an impl module`() {
    val project = createPublicModule()
    project.plugins.apply("java-test-fixtures")
    project.dependencies.add("testFixturesImplementation", project.project(":library:impl"))

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val task = project.testFixturesDependencyCheckTask()
    assertFailure { task.checkDependencies() }.isInstanceOf<GradleException>()
  }

  @Test
  fun `public test fixture api dependencies cannot include an impl module`() {
    val project = createPublicModule()
    project.plugins.apply("java-test-fixtures")
    project.dependencies.add("testFixturesApi", project.project(":library:impl"))

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    val task = project.testFixturesDependencyCheckTask()
    assertFailure { task.checkDependencies() }.isInstanceOf<GradleException>()
  }

  @Test
  fun `public test fixtures can depend on testing modules`() {
    val project = createPublicModule()
    project.plugins.apply("java-test-fixtures")
    project.dependencies.add("testFixturesImplementation", project.project(":library:testing"))

    project.appPlatform.enableModuleStructure(true)
    project.evaluate()

    project.testFixturesDependencyCheckTask().checkDependencies()
  }

  @Test
  fun `test fixtures can be enabled after module structure`() {
    val project = createPublicModule()
    project.appPlatform.enableModuleStructure(true)

    project.plugins.apply("java-test-fixtures")
    project.evaluate()

    assertThat(project.tasks.names).contains("checkModuleStructureDependenciesJvmTestFixtures")
  }

  @Test
  fun `disabled dependency checks also skip test fixture checks`() {
    val project = createPublicModule()
    project.plugins.apply("java-test-fixtures")

    project.appPlatform.enableModuleStructure { options -> options.enableDependencyCheck(false) }
    project.evaluate()

    val task = project.testFixturesDependencyCheckTask()
    assertThat(task.onlyIf.isSatisfiedBy(task)).isFalse()
  }

  @Test
  fun `Android KMP main compilation dependencies are checked`() {
    val project = createModule(name = "impl")
    project.plugins.apply(PluginIds.KOTLIN_MULTIPLATFORM)
    project.kmpExtension.jvm("android")
    project.plugins.apply(AppPlatformPlugin::class.java)
    project.registerModuleStructureDependencyCheckTask()
    project.plugins.apply(PluginIds.ANDROID_KMP_LIBRARY)

    val compileConfigurationName =
      project.kmpExtension.targets
        .getByName("android")
        .compilations
        .getByName("main")
        .compileDependencyConfigurationName
    project.dependencies.add(compileConfigurationName, "com.example:forbidden-impl:1.0")

    val task =
      project.tasks
        .named(
          "checkModuleStructureDependenciesAndroid",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    assertThat(task.moduleCompileClasspath).contains("com.example:forbidden-impl:1.0")
    assertFailure { task.checkDependencies() }.isInstanceOf<GradleException>()
  }

  @Test
  fun `Android KMP test compilation dependencies are checked`() {
    val project = createModule(name = "impl")
    project.plugins.apply(PluginIds.KOTLIN_MULTIPLATFORM)
    project.kmpExtension.jvm("android")
    project.plugins.apply(AppPlatformPlugin::class.java)
    project.registerModuleStructureDependencyCheckTask()
    project.plugins.apply(PluginIds.ANDROID_KMP_LIBRARY)

    project.dependencies.add("androidTestImplementation", "com.example:forbidden-impl:1.0")

    val task =
      project.tasks
        .named(
          "checkModuleStructureDependenciesAndroidTest",
          ModuleStructureDependencyCheckTask::class.java,
        )
        .get()
    assertThat(task.testCompilation.get()).isTrue()
    assertThat(task.moduleCompileClasspath).contains("com.example:forbidden-impl:1.0")
    assertFailure { task.checkDependencies() }.isInstanceOf<GradleException>()
  }

  private fun createImplModule(): Project {
    val project = createModule(name = "impl")
    project.plugins.apply(PluginIds.KOTLIN_JVM)
    project.configurations.maybeCreate("compileClasspath")
    project.plugins.apply(AppPlatformPlugin::class.java)
    return project
  }

  private fun Project.desktopTestWithDependency(
    dependency: Project,
  ): ModuleStructureDependencyCheckTask {
    plugins.apply(PluginIds.KOTLIN_MULTIPLATFORM)
    kmpExtension.jvm("desktop")
    plugins.apply(AppPlatformPlugin::class.java)
    dependencies.add("desktopTestImplementation", dependency)
    appPlatform.enableModuleStructure { options ->
      options.allowLibraryImplToImplDependencies(true)
    }
    evaluate()

    return tasks
      .named(
        "checkModuleStructureDependenciesDesktopTest",
        ModuleStructureDependencyCheckTask::class.java,
      )
      .get()
  }

  private fun createModule(name: String): Project {
    val rootProject = ProjectBuilder.builder().withName("root").build()
    val libraryProject =
      ProjectBuilder.builder().withName("library").withParent(rootProject).build()
    ProjectBuilder.builder().withName("public").withParent(libraryProject).build()

    return ProjectBuilder.builder().withName(name).withParent(libraryProject).build()
  }

  private fun createPublicModule(): Project {
    val rootProject = ProjectBuilder.builder().withName("root").build()
    val libraryProject =
      ProjectBuilder.builder().withName("library").withParent(rootProject).build()
    ProjectBuilder.builder().withName("impl").withParent(libraryProject).build()
    ProjectBuilder.builder().withName("testing").withParent(libraryProject).build()

    val project = ProjectBuilder.builder().withName("public").withParent(libraryProject).build()
    project.plugins.apply(PluginIds.KOTLIN_JVM)
    project.configurations.maybeCreate("compileClasspath")
    project.plugins.apply(AppPlatformPlugin::class.java)
    return project
  }

  private fun Project.createLibrary(name: String, vararg moduleNames: String) {
    val library = ProjectBuilder.builder().withName(name).withParent(rootProject).build()
    moduleNames.forEach { moduleName ->
      ProjectBuilder.builder().withName(moduleName).withParent(library).build()
    }
  }

  private val Project.archivesName: Property<String>
    get() = extensions.getByType(BasePluginExtension::class.java).archivesName

  private fun Project.dependencyCheckTask(): ModuleStructureDependencyCheckTask =
    tasks
      .named("checkModuleStructureDependenciesJvm", ModuleStructureDependencyCheckTask::class.java)
      .get()

  private fun Project.testFixturesDependencyCheckTask(): ModuleStructureDependencyCheckTask =
    tasks
      .named(
        "checkModuleStructureDependenciesJvmTestFixtures",
        ModuleStructureDependencyCheckTask::class.java,
      )
      .get()

  private fun Project.testDependencyCheckTask(): ModuleStructureDependencyCheckTask =
    tasks
      .named(
        "checkModuleStructureDependenciesJvmTest",
        ModuleStructureDependencyCheckTask::class.java,
      )
      .get()

  private fun Project.evaluate() {
    (this as ProjectInternal).evaluate()
  }

  private fun Project.assertHasPublicModuleDependency() {
    val projectDependencies =
      configurations.getByName("api").dependencies.filterIsInstance<ProjectDependency>().map {
        dependency ->
        dependency.path
      }

    assertThat(projectDependencies).contains(":library:public")
  }
}
