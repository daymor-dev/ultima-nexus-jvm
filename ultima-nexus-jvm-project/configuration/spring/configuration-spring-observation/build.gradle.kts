plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the framework observation aspect, convention, and operation-selection predicate with a runtime toggle."

dependencies {
    api(projects.applicationContractMetrics)
    api(projects.observationMicrometer)
    api(libs.micrometer.core)
    api(libs.micrometer.observation)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(projects.annotationJvm)
    implementation(libs.micrometer.commons)
    compileOnly(libs.aspectjweaver)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.aspectjweaver)
    testRuntimeOnly(libs.spring.boot)
}
