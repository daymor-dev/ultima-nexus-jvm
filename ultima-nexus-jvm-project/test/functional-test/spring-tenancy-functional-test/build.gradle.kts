plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Tenancy functional test interfaces (row-level @TenantScoped isolation)."

dependencies {
    api(projects.springFunctionalTest)
    api(projects.springWritableFunctionalTest)
    api(libs.junit.jupiter.api)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

dependencyAnalysis {
    issues {
        onRuntimeOnly {
            exclude("org.springframework:spring-web")
        }
    }
}
