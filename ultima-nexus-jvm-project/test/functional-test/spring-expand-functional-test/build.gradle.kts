plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Expand functional test interfaces (?expand= fetch-graph, single-statement no-N+1)."

dependencies {
    api(projects.springJpaFunctionalTest)
    api(libs.junit.jupiter.api)
    implementation(projects.springFunctionalTest)
    implementation(libs.jakarta.persistence.api)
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
