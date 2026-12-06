plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Processor Source Javac - Java annotation-processing backend of the source model."

dependencies {
    api(projects.processorSourceModel)
    api(libs.javapoet)

    integrationTestImplementation(libs.assertj.core)
    integrationTestImplementation(libs.jspecify)

    testImplementation(testFixtures(projects.processorJavaCommon))
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
