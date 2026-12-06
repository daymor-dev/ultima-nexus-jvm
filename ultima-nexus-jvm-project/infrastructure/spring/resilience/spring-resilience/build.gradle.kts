plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractMetrics)
    api(projects.applicationContractResilience)
    api(libs.reactor.core)
    api(libs.spring.aop)
    implementation(libs.reactive.streams)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Inbound-resilience backends: the MeteredResilienceGate recording " +
        "admitted / shed / timed-out outcomes through the neutral metrics seam, the ResilienceServiceInterceptor " +
        "applying a policy at the generated service boundary, and the ReactiveResilienceGuard doing the same for a " +
        "WebFlux pipeline with real cancellation at the budget."
