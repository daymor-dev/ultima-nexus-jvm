plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Adapter - Composable type adaptation and transformation chain primitives."

dependencies {

    integrationTestImplementation(projects.adapterInputBulk)
    integrationTestImplementation(projects.adapterInputFilter)
    integrationTestImplementation(projects.adapterInputLink)
    integrationTestImplementation(projects.adapterInputPagination)
    integrationTestImplementation(projects.adapterInputProjection)
    integrationTestImplementation(projects.adapterInputReadable)
    integrationTestImplementation(projects.adapterInputWritable)
    integrationTestImplementation(libs.junit.jupiter.params)

    testImplementation(libs.assertj.core)
}
