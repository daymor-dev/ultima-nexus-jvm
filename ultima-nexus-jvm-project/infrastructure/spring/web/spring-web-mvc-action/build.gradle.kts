plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Spring MVC - Controller interface for business-action endpoints (POST /{id}/<action>)."

dependencies {
    api(projects.adapterInputAction)
    api(libs.spring.web)

    testImplementation(projects.adapter)
    testImplementation(projects.applicationContractAction)
    testImplementation(libs.assertj.core)
}
