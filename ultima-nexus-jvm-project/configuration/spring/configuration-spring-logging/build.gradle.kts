plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the framework LoggingObservationHandler, LoggingContext, per-request MdcCorrelationIdFilter, and authenticated-user tracing filter behind runtime toggles."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractLogging)
    api(projects.applicationContractSecurity)
    api(projects.springLogging)
    api(libs.micrometer.observation)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.micrometer.observation.test)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.logback.classic)
}
