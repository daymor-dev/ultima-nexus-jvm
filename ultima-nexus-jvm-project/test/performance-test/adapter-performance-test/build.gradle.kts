plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Adapter performance benchmark infrastructure."

dependencies {
    api(projects.adapter)
    api(libs.jmh.core)
    implementation(libs.junit.jupiter.api)
    compileOnly(libs.jspecify)
    annotationProcessor(libs.jmh.generator.annprocess)
}
