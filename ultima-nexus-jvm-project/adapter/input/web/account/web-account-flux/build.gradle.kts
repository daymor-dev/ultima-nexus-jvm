plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.accountCore)
    api(projects.applicationContractAccount)
    api(projects.webAccount)
    api(libs.reactor.core)
    api(libs.spring.core)
    api(libs.spring.security.core)
    api(libs.spring.security.oauth2.jose)
    api(libs.spring.web)
    implementation(projects.reactorFlow)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Adapter - Local account routes for the reactive stack: WebFlux controllers over the " +
        "stack-neutral account services for sign-in, refresh, sign-out, registration, address confirmation, " +
        "password recovery and change, username and address change, re-authentication and account deletion, with " +
        "the cookie carrier of a browser, the cross-site refusal and the problem answers that reveal nothing about " +
        "which accounts exist."
