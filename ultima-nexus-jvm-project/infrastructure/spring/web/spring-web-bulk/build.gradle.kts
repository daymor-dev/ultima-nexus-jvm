plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring Web - Bulk/filtered-write cross-cutting utilities: request normaliser, response encoder, Prefer-header parser, safety validator, bulk item validator, idempotency hook."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractBulk)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPatch)
    api(projects.springWebPatch)
    api(libs.spring.context)
    api(libs.spring.web)
    implementation(projects.applicationException)
    implementation(libs.jakarta.validation.api)

    testImplementation(libs.assertj.core)
}
