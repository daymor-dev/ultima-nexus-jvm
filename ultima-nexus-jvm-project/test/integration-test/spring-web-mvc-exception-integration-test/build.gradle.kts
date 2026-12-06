plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Exception handler controller integration" + " test interfaces."

dependencies {
    api(libs.junit.jupiter.api)
    api(libs.spring.test)
    implementation(projects.springWebMvcException)
    implementation(libs.hamcrest)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
}
