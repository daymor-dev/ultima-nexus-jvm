import org.gradle.process.CommandLineArgumentProvider

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Multiplatform Example - Focused annotation-driven app showing " +
        "@GenerateFrontend(backends = \"compose\", offline = true): one entity generates the REST backend here and " +
        "the offline-capable Compose Multiplatform screens in the module beside it."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "Events",
        "ExposeStream",
        "GenerateClient",
        "GenerateFrontend",
        "GenerateTests",
        "ListView",
        "UiField",
        "Queryable",
        "Filter",
        "DetailView",
        "Wizard",
        "StoreFile",
        "ImageRenditions",
        "Secured",
        "Bulk",
        "Aggregatable",
        "Groupable",
        "History",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-file-image-ffmpeg:${project.version}")
}

abstract class TranslationArguments : CommandLineArgumentProvider {

    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val bundles: ConfigurableFileCollection

    @get:Internal abstract val directory: DirectoryProperty

    @get:Input abstract val kotlinPackage: Property<String>

    override fun asArguments(): Iterable<String> =
        listOf(
            "-Aultimanexus.kmp.translations=${directory.get().asFile}",
            "-Aultimanexus.kmp.translations.package=${kotlinPackage.get()}",
        )
}

abstract class ShellArguments : CommandLineArgumentProvider {

    @get:Input abstract val name: Property<String>

    @get:Input abstract val androidPackage: Property<String>

    @get:Internal abstract val androidRoot: DirectoryProperty

    override fun asArguments(): Iterable<String> =
        listOf(
            "-Aultimanexus.kmp.shell=${name.get()}",
            "-Aultimanexus.kmp.shell.android=${androidRoot.get().asFile}",
            "-Aultimanexus.kmp.shell.android.package=${androidPackage.get()}",
        )
}

tasks.named<JavaCompile>("compileJava") {
    options.compilerArgumentProviders.add(
        objects.newInstance<ShellArguments>().apply {
            name.set("Tickets")
            androidPackage.set("dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform")
            androidRoot.set(layout.projectDirectory.dir("../example-spring-multiplatform-android/src/main/kotlin"))
        }
    )

    options.compilerArgumentProviders.add(
        objects.newInstance<TranslationArguments>().apply {
            directory.set(layout.projectDirectory.dir("src/main/resources"))
            bundles.from(fileTree("src/main/resources") { include("messages*.properties") })
            kotlinPackage.set("dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.i18n")
        }
    )
}
