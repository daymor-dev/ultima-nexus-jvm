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
    api(projects.springSecurityReactive)
    api(libs.reactor.core)
    api(libs.spring.web)
    implementation(projects.springWebMvcStream)
    implementation(libs.reactive.streams)

    testImplementation(projects.applicationContractEvent)
    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive change-feed web transport: the ReactiveControllerStream base that " +
        "serves an entity's live change feed as a Server-Sent Events endpoint on the WebFlux stack, resolving the " +
        "caller's ownership scope from the Reactor context so an @OwnedBy entity streams only the caller's rows."
