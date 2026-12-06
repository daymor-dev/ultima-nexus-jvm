plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Write-side controller integration test" +
        " interfaces (save, updateById, patchById, deleteById)."

dependencies {
    api(projects.springWebMvcIntegrationTest)
    api(libs.junit.jupiter.api)
    implementation(projects.applicationException)
    implementation(projects.springWebMvcWritable)
    implementation(libs.spring.test)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
}
