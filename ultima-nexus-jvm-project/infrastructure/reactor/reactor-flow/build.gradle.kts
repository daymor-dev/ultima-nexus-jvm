plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - The one crossing between Project Reactor and java.util.concurrent.Flow. " +
        "ReactorFlow converts a Reactor publisher to a Flow.Publisher and back without losing the subscriber " +
        "context, so a reactive transaction, the security context or any other context value written by the " +
        "transport still reaches the database client below a vendor-neutral port."

dependencies {
    api(libs.reactive.streams)
    api(libs.reactor.core)
    api(libs.spring.boot)
    api(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
