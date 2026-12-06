plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring Web - Content-type-driven PATCH parsers + negotiator (RFC 6902 / RFC 7396 / partial-DTO)."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractPatch)
    api(libs.spring.web)
    implementation(projects.applicationException)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
}
