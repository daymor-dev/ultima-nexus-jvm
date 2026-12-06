plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Backs the vendor-neutral ConfigSourcePort with Spring's Environment, so " +
        "an application reading configuration through the neutral port transparently sees every source Spring " +
        "resolves — including a Config Server or Kubernetes ConfigMaps imported through spring.config.import."

dependencies {
    api(projects.applicationContractConfig)
    api(libs.commons.logging)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(libs.jackson.databind)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
