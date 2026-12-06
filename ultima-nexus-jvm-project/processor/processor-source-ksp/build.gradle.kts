plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
}

description = "Ultima Nexus JVM Processor Source KSP - Kotlin symbol-processing backend of the source model."

dependencies {
    api(projects.processorSourceModel)
    api(libs.javapoet)
    api(libs.ksp.symbol.processing.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jetbrains.annotations)
    testImplementation(libs.kotlin.compile.testing)
    testImplementation(libs.kotlin.compile.testing.ksp)
    testImplementation(libs.kotlin.compiler.embeddable)
    testRuntimeOnly(libs.ksp.symbol.processing)
    testRuntimeOnly(libs.ksp.symbol.processing.aa.embeddable)
    testRuntimeOnly(libs.ksp.symbol.processing.common.deps)
}

dependencyAnalysis {
    issues {
        onDuplicateClassWarnings { severity("ignore") }
    }
}
