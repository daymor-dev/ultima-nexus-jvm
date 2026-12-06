plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor DTO - Generates domain-model impls, DTO records, " +
        "and MapStruct mappers from user-annotated types."

dependencies {
    api(projects.annotationJvm)
    api(projects.processorJavaCommon)
    api(projects.processorSourceModel)
    api(libs.javapoet)
    implementation(projects.processorSourceJavac)

    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
}
