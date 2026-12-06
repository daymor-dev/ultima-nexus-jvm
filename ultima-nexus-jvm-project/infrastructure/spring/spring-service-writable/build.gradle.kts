plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring Service - Transactional service layer for write-side use cases."

dependencies {
    api(projects.applicationContractFilter)
    api(projects.applicationContractPatch)
    api(projects.applicationContractReadable)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractWritable)
    api(projects.applicationPortInputFilter)
    api(projects.applicationPortInputWritable)
    api(projects.applicationPortOutputReadable)
    api(projects.applicationPortOutputWritable)
    api(projects.domainIdentifiable)
    api(libs.spring.tx)
    implementation(projects.applicationException)
    runtimeOnly(libs.spring.core)

    testImplementation(projects.applicationPortOutputFilter)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
