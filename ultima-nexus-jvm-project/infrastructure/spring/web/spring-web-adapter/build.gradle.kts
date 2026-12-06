plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Spring Web - ResponseEntity adapter for HTTP response construction."

dependencies {
    api(projects.adapter)
    api(projects.applicationContractFile)
    api(libs.spring.web)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
}
