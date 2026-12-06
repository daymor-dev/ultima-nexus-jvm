plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractChangefeed)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(projects.springChangefeed)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.applicationContractEvent)
    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Change-feed backend: registers the default ChangeFeedPort and " +
        "ChangeFeedPublisher over one in-process SinkChangeFeed, and the EntityEventChangeFeedBridge that fans each " +
        "committed change onto it, so a generated @ExposeStream endpoint has a feed to subscribe to without any " +
        "hand-wiring."
