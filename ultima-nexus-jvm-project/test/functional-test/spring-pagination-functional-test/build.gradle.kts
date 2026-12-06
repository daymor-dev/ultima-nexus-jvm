plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Pagination functional test interfaces (findAll with page/size/sort, " +
        "cursor round-trip, filterable findAll operator matrix)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.awaitility)
    api(libs.junit.jupiter.api)
    implementation(libs.assertj.core)
    implementation(libs.json.path)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
    runtimeOnly(libs.hamcrest)
}

dependencyAnalysis {
    issues {
        onRuntimeOnly {
            exclude("org.springframework:spring-web")
        }
        onUnusedDependencies {
            exclude("org.awaitility:awaitility")
        }
    }
}
