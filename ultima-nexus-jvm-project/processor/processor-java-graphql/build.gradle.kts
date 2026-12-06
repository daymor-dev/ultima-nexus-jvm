plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor GraphQL - Application-framework-neutral GraphQL emission: the SDL schema renderer " +
        "and writer, the published surface, the type and relationship naming a generated resolver builds on, and the " +
        "roles each field of a secured entity requires."

dependencies {
    api(projects.annotationJvm)
    api(projects.processorJavaCommon)
    api(projects.processorSourceModel)
    api(libs.javapoet)

    testImplementation(testFixtures(projects.processorJavaCommon))
    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
}
