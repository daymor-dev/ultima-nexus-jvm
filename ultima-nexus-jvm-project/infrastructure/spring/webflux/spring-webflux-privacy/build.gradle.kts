plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractPrivacy)
    api(libs.reactor.core)
    api(libs.spring.web)
    implementation(projects.annotationJvm)
    implementation(projects.applicationException)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive data-privacy web transport: the ReactiveControllerPrivacy base " +
        "answering a data subject's right of access and right to erasure over WebFlux, streaming a large subject " +
        "export record by record rather than materialising it, and reporting a lawfully withheld erasure as " +
        "409 Conflict."
