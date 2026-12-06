plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - Inbound-resilience contracts: ResilienceGate (vendor-neutral at-the-operation-boundary SPI) + ResiliencePolicy value model for bulkhead concurrency, load shedding, and call timeouts, with a JDK-only SemaphoreResilienceGate default."
