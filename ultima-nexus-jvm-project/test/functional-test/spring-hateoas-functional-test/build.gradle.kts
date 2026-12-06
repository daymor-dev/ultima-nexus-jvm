plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - HAL/HATEOAS functional test interfaces (_links, _embedded)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    implementation(libs.assertj.core)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
}

dependencyAnalysis { issues { onRuntimeOnly { exclude("org.springframework:spring-web") } } }
