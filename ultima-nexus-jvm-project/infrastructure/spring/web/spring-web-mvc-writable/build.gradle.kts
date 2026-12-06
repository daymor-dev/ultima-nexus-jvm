plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Spring MVC - Controller interfaces for mutating endpoints " + "(POST, PUT, DELETE)."

dependencies {
    api(projects.adapterInputWritable)
    api(projects.annotationJvm)
    api(projects.applicationContractReadable)
    api(projects.springWebPatch)
    api(libs.spring.context)
    api(libs.spring.web)
    implementation(projects.applicationContractPatch)
    implementation(projects.applicationContractWritable)
    implementation(projects.domainIdentifiable)
    implementation(libs.jakarta.validation.api)

    testImplementation(projects.adapter)
    testImplementation(projects.applicationException)
    testImplementation(projects.applicationPortInputWritable)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}
