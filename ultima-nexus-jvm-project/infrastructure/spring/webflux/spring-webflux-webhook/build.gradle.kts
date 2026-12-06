plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractWebhook)
    api(libs.reactor.core)
    api(libs.spring.web)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Non-blocking managed-webhook web transport: the " +
        "ReactiveControllerWebhookSubscription base exposing the same self-service registry as the blocking " +
        "controller at the same paths, so an external consumer integrates against one API whichever stack the " +
        "application runs on."
