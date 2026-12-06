plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - GraphQL functional test support " +
        "(the tester harness plus the query/mutation assertion suite a generated GraphQL surface must satisfy)."

dependencies {
    api(libs.junit.jupiter.api)
    api(libs.spring.boot.starter.graphql.test)
    api(libs.spring.graphql.test)
    compileOnly(libs.jspecify)
    runtimeOnly(libs.jackson3.core)
    runtimeOnly(libs.jackson3.databind)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.boot:spring-boot-starter-graphql-test")
        }
    }
}
