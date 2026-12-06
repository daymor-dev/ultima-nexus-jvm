plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - SPLIT-DTO functional test interfaces (server-owned read-only field rejection / response-echo)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
    runtimeOnly(libs.json.path)
}

dependencyAnalysis {
    issues {
        onRuntimeOnly {
            exclude("org.springframework:spring-web")
        }
    }
}
