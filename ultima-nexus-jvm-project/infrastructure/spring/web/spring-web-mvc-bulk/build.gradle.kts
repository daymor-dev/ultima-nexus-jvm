plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring MVC - Controller interfaces for body-driven bulk write endpoints on the /bulk sub-path."

dependencies {
    api(projects.adapterInputBulk)
    api(projects.annotationJvm)
    api(projects.applicationContractBulk)
    api(projects.applicationContractPatch)
    api(projects.springWebBulk)
    api(projects.springWebPatch)
    api(libs.jakarta.validation.api)
    api(libs.spring.beans)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.applicationContractWritable)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)
    implementation(libs.spring.webmvc)
}
