plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Frontend functional test interfaces (htmx render + Vaadin data-binding, end-to-end)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.spring.core)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
}

dependencyAnalysis {
    issues {
        onRuntimeOnly {
            exclude("org.springframework:spring-web")
        }
    }
}
