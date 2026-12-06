plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Reactive WebFlux exception handling: registers the reactive " +
        "@RestControllerAdvice that maps the framework's BaseException subclasses (including " +
        "TransitionRejectedException) to RFC 9457 problem-detail responses with the correct HTTP status on the " +
        "non-blocking WebFlux stack. Backs off when the application supplies its own handler."

dependencies {
    api(projects.springWebException)
    api(projects.springWebfluxException)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.reactor.core)
    testRuntimeOnly(libs.spring.tx)
    testRuntimeOnly(libs.spring.webflux)
}
