plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor Spring Application - Tier 3 annotation processor generating a complete application."

dependencies {
    api(projects.processorJavaCommon)
    api(projects.processorSourceModel)
    api(libs.javapoet)
    implementation(projects.processorJavaJpa)
    implementation(projects.processorJavaSpring)
    implementation(projects.processorJavaSpringStack)
    implementation(projects.processorSourceJavac)

    integrationTestImplementation(testFixtures(projects.processorJavaCommon))
    integrationTestCompileOnly(libs.jspecify)

    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
}
