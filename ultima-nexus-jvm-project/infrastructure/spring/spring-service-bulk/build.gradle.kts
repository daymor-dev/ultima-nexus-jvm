plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring Service - Transactional service layer for body-driven bulk write use cases."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractBulk)
    api(projects.applicationContractMetrics)
    api(projects.applicationContractPatch)
    api(projects.applicationPortInputBulk)
    api(projects.applicationPortOutputReadable)
    api(projects.applicationPortOutputWritable)
    api(projects.domainIdentifiable)
    api(projects.springServiceWritable)
    api(libs.spring.tx)
    implementation(projects.applicationContractWritable)
    implementation(projects.applicationException)
    runtimeOnly(libs.spring.core)

    testImplementation(projects.applicationContractSecurity)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
