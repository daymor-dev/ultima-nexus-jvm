plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Reactive test support. Adds Reactor's StepVerifier and the @WebFluxTest slice, " +
        "which the generated unit and controller-slice tests of a reactive (WebFlux) application compile and run " +
        "against. Declare it on a reactive application only: a blocking application neither needs nor gets it."

dependencies {
    api(libs.reactor.test)
    api(libs.spring.boot.webflux.test)
}
