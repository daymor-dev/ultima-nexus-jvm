plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux Bulk - Reactive controller interfaces for the body-driven bulk write " +
        "endpoints on the /bulk sub-path, answering the same wire contract as the blocking MVC ones."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractBulk)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPatch)
    api(projects.applicationPortInputReactive)
    api(projects.springWebBulk)
    api(projects.springWebPatch)
    api(projects.springWebfluxRest)
    api(libs.jakarta.validation.api)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    api(libs.spring.webflux)
    implementation(projects.applicationContractSecurity)
    implementation(projects.applicationContractWritable)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)
    implementation(libs.reactive.streams)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
