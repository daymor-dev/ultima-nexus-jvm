plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - In-process domain-event runtime: the SpringEventPublisher that forwards each " +
        "EntityEvent to Spring's ApplicationEventPublisher so transaction-bound listeners receive it after the write " +
        "transaction commits."

dependencies {
    api(projects.applicationContractEvent)
    api(libs.spring.context)

    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
