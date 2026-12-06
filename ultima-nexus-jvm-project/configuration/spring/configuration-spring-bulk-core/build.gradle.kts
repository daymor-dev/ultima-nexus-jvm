plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Bulk core wiring shared by the blocking and reactive web stacks: the " +
        "ultima-nexus.bulk.* properties and the stack-neutral request helpers (Prefer parser, safety validator, " +
        "response encoder, request parser)."

dependencies {
    api(projects.annotationJvm)
    api(projects.springWebBulk)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)

    testImplementation(libs.assertj.core)
    testImplementation(libs.junit.jupiter.api)
}
