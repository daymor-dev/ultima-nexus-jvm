plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring MVC - Global exception handler with @ControllerAdvice support."

dependencies {
    api(projects.applicationContractResilience)
    api(projects.applicationException)
    api(projects.springWebException)
    api(libs.spring.web)
    api(libs.spring.webmvc)
    implementation(libs.slf4j.api)
    implementation(libs.spring.context)
    compileOnly(libs.jakarta.persistence.api)
    compileOnly(libs.jakarta.servlet.api)
    compileOnly(libs.spring.tx)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.core)

    testImplementation(projects.applicationContractAi)
    testImplementation(projects.applicationContractHttp)
    testImplementation(projects.reactorFlow)
    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.persistence.api)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.test)
    testImplementation(libs.spring.tx)
    testRuntimeOnly(libs.jackson3.core)
    testRuntimeOnly(libs.jackson3.databind)
}
