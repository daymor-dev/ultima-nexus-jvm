plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.applicationContractJob)
    api(projects.applicationContractSchedule)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(libs.slf4j.api)
    compileOnly(projects.aiQuota)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.webflux)
    compileOnly(libs.spring.webmvc)
    runtimeOnly(libs.spring.core)

    testImplementation(projects.aiQuota)
    testImplementation(projects.dsljsonSerializer)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.core)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.security.core)
    testImplementation(libs.spring.test)
    testImplementation(libs.spring.web)
    testRuntimeOnly(libs.dsl.json)
    testRuntimeOnly(libs.jackson3.core)
    testRuntimeOnly(libs.jackson3.databind)
    testRuntimeOnly(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.webflux)
    testRuntimeOnly(libs.spring.webmvc)
}

description =
    "Ultima Nexus JVM Configuration - Opt-in operator routes for the blocking and the reactive stack: list the " +
        "registered schedules with their last run and run one now, show the AI quota status and the background-job " +
        "counts per state. Each route group exists only when ultima-nexus.admin.<group>.role names the role that " +
        "may call it, so nothing is exposed by default."
