plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the domain-event runtime from ultima-nexus.events.*: the " +
        "default in-process EventPublisherPort backed by Spring's ApplicationEventPublisher, conditional on the " +
        "absence of an application-supplied publisher so a broker backend can take over."

dependencies {
    api(projects.applicationContractEvent)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.springEvent)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
