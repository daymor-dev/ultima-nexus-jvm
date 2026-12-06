plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
}

description = "Ultima Nexus JVM Processor Kotlin Stack - Kotlin symbol processor emitting the CRUD stack."

dependencies {
    api(projects.processorJavaCommon)
    api(projects.processorJavaJpa)
    api(projects.processorSourceModel)
    api(libs.ksp.symbol.processing.api)
    implementation(projects.processorJavaDto)
    implementation(projects.processorJavaGraphql)
    implementation(projects.processorJavaGrpc)
    implementation(projects.processorJavaSpring)
    implementation(projects.processorJavaSpringApplication)
    implementation(projects.processorJavaSpringStack)
    implementation(projects.processorJavaSpringTest)
    implementation(projects.processorSourceKsp)
    implementation(libs.javapoet)
    runtimeOnly(projects.processorJavaHibernate)

    testImplementation(libs.assertj.core)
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
