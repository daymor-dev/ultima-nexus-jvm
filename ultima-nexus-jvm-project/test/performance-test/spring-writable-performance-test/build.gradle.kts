plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Write-side endpoint performance benchmarks (save, updateById, patchById, deleteById)."

dependencies {
    api(projects.springPerformanceTest)
    api(libs.jmh.core)
    implementation(libs.junit.jupiter.api)
    implementation(libs.spring.test)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
    annotationProcessor(libs.jmh.generator.annprocess)
}
