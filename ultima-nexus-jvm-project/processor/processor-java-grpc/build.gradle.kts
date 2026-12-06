plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor gRPC - Application-framework-neutral gRPC emission: the .proto contract renderer " +
        "and the service implementation driving the entity's input ports, bound into a host framework's component " +
        "model through the transport-binding SPI."

dependencies {
    api(projects.annotationJvm)
    api(projects.processorJavaCommon)
    api(projects.processorSourceModel)
    api(libs.javapoet)

    testImplementation(testFixtures(projects.processorJavaCommon))
    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
}
