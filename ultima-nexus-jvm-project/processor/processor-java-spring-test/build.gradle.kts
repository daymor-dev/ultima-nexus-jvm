plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor Spring Test - @GenerateTests annotation processor emitting unit, integration, " +
        "functional and performance test classes that implement the framework's test-base interfaces."

dependencies {
    api(projects.annotationJvm)
    api(projects.processorJavaCommon)
    api(projects.processorSourceModel)
    api(libs.javapoet)
    implementation(projects.processorJavaGraphql)
    implementation(projects.processorJavaSpring)
    implementation(projects.processorSourceJavac)
    runtimeOnly(projects.processorJavaJpa)

    integrationTestImplementation(libs.assertj.core)
    integrationTestRuntimeOnly(projects.applicationContractProjection)
    integrationTestRuntimeOnly(projects.processorJavaHibernate)
    integrationTestRuntimeOnly(projects.processorJavaSpringStack)

    testImplementation(testFixtures(projects.processorJavaCommon))
    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
}
