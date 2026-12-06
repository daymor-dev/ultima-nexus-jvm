plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Processor JPA - Plain JPA 3.2 emission (vendor-neutral)."

dependencies {
    api(projects.processorJavaCommon)
    api(projects.processorSourceModel)
    api(libs.javapoet)
    implementation(projects.domainIdentifiable)
    implementation(projects.processorSourceJavac)
    runtimeOnly(projects.processorJavaDto)

    integrationTestImplementation(projects.annotationJvm)
    integrationTestRuntimeOnly(projects.processorJavaHibernate)

    testImplementation(testFixtures(projects.processorJavaCommon))
    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(projects.processorJavaHibernate)
}
