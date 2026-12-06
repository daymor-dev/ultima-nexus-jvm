plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive SecurityContextAccessor: reads the acting principal from the " +
        "Reactor context so field-level authorization, principal-stamped logging and every other reader of the " +
        "neutral security seam see the same user on WebFlux that they see on the servlet stack."

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractSecurity)
    api(libs.reactor.core)
    implementation(projects.reactorFlow)
    implementation(projects.springSecurity)
    implementation(libs.micrometer.context.propagation)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)
    implementation(libs.spring.security.core)
    runtimeOnly(libs.spring.core)
    runtimeOnly(libs.spring.web)

    allTestRuntimeOnly(libs.spring.security.core)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
