plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Read-side controller integration test" + " interfaces (findById, existsById)."

dependencies {
    api(projects.springWebMvcIntegrationTest)
    api(libs.junit.jupiter.api)
    implementation(projects.applicationException)
    implementation(projects.springWebMvcReadable)
    implementation(libs.spring.test)
    implementation(libs.spring.web)
    compileOnly(libs.hamcrest)
    compileOnly(libs.jspecify)
}
