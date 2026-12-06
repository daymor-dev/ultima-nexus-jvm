plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Spring MVC - Controller interfaces for read-only endpoints (GET)."

dependencies {
    api(projects.adapterInputReadable)
    api(projects.applicationContractReadable)
    api(libs.spring.web)
    implementation(projects.domainIdentifiable)
    implementation(projects.springWebAdapter)

    testImplementation(projects.adapter)
    testImplementation(projects.applicationPortInputReadable)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}
