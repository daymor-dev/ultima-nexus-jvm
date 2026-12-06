plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring Web - PageRequestArgumentResolver binding ?page=/?size=/?sort=/?after=/?before= query params to FindAllQuery."

dependencies {
    api(projects.applicationContractPagination)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.applicationException)
    compileOnly(libs.jakarta.servlet.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.spring.test)
}
