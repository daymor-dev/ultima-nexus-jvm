plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Processor Hibernate - Hibernate-proxy-aware compile-time code generation."

dependencies {
    api(projects.processorJavaCommon)
    api(projects.processorSourceModel)
    api(libs.javapoet)
    implementation(projects.processorJavaJpa)
    compileOnly(libs.hibernate.core)

    integrationTestImplementation(projects.annotationJvm)

    testImplementation(testFixtures(projects.processorJavaCommon))
    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.junit.jupiter)
}
