plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Natural-id lookup runtime wiring: the NaturalIdExecutorHolder bridge that " +
        "connects the application's EntityManagerFactory to the business-key repository fragment."

dependencies {
    api(projects.springDataNaturalid)
    api(libs.jakarta.persistence.api)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    runtimeOnly(libs.spring.boot)

    testRuntimeOnly(libs.logback.classic)
}
