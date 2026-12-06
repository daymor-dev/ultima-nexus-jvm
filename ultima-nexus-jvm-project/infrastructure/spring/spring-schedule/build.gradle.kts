plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractSchedule)
    api(libs.spring.context)
    implementation(libs.slf4j.api)
    implementation(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}

description =
    "Ultima Nexus JVM Spring Infrastructure - Spring TaskScheduler backend for the transport-neutral scheduling port."
