plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.lombok)
}

description = "Ultima Nexus JVM Web - Exception types following RFC 9457 Problem Detail for HTTP APIs."

dependencies {
    api(projects.applicationException)

    testImplementation(libs.assertj.core)
}
