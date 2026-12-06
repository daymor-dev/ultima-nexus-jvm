plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor jOOQ - Plain-POJO entity emission for the jOOQ persistence backend (vendor-neutral; " +
        "no JPA mapping annotations), keeping jOOQ entity generation fully separate from the JPA processor."

dependencies {
    api(projects.processorJavaCommon)
    api(libs.javapoet)

    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
}
