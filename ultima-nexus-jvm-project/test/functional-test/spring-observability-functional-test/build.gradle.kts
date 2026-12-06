plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Observability functional test interfaces " +
        "(Micrometer observation recorded for @Observed services)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.micrometer.observation.test)
    api(libs.spring.boot.test)
    api(libs.spring.context)
    implementation(libs.assertj.core)
    implementation(libs.micrometer.observation)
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
