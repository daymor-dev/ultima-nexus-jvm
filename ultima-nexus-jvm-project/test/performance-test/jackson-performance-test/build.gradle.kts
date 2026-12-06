plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Jackson serializer performance benchmark infrastructure."

dependencies {
    api(projects.jacksonSerializer)
    api(libs.jmh.core)
    implementation(libs.junit.jupiter.api)
    compileOnly(libs.jspecify)
    compileOnly(libs.spotbugs.annotations)
    annotationProcessor(libs.jmh.generator.annprocess)
}
