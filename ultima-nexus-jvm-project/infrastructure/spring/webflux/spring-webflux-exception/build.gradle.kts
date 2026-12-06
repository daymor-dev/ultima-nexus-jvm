plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux exception handling - A reactive @RestControllerAdvice that maps the framework's " +
        "BaseException subclasses (including TransitionRejectedException) to RFC 9457 problem-detail responses with " +
        "the correct HTTP status on the non-blocking WebFlux stack, mirroring the blocking MVC handler, plus the " +
        "inbound-resilience failures a saturated bound raises (503 with Retry-After, and 504 for a timed-out call)."

dependencies {
    api(projects.applicationContractResilience)
    api(projects.applicationException)
    api(projects.springWebException)
    api(libs.spring.web)
    implementation(projects.webException)
    implementation(libs.slf4j.api)
    implementation(libs.spring.context)
    implementation(libs.spring.core)
    compileOnly(libs.r2dbc.spi)
    compileOnly(libs.spring.tx)

    testImplementation(projects.applicationContractAi)
    testImplementation(projects.applicationContractHttp)
    testImplementation(projects.reactorFlow)
    testImplementation(libs.assertj.core)
    testImplementation(libs.r2dbc.spi)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.test)
    testImplementation(libs.spring.tx)
    testRuntimeOnly(libs.jackson3.core)
    testRuntimeOnly(libs.jackson3.databind)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.spring.webflux)
}
