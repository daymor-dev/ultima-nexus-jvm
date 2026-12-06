plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring MVC - HATEOAS runtime: per-request link prefix cache, cursor-aware paged model, and the base helper the generated *LinkBuilder extends."

dependencies {
    api(projects.applicationContractPagination)
    api(libs.spring.hateoas)
    implementation(projects.domainIdentifiable)
    implementation(projects.webHateoas)
    implementation(libs.spring.core)
    implementation(libs.spring.web)
    implementation(libs.spring.webmvc)
    compileOnly(libs.jackson.annotations)

    integrationTestImplementation(libs.spring.beans)
    integrationTestImplementation(libs.spring.context)
    integrationTestCompileOnly(libs.jackson.annotations)
    integrationTestCompileOnly(libs.jackson3.databind)
    integrationTestRuntimeOnly(libs.jackson3.core)
    integrationTestRuntimeOnly(libs.jackson3.databind)
    integrationTestRuntimeOnly(libs.logback.classic)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.spring.test)
    testCompileOnly(libs.jackson.annotations)
}
