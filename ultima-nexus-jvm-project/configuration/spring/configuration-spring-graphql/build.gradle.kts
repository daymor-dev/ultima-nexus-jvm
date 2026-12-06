plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.applicationContractChangefeed)
    api(projects.applicationContractPagination)
    api(projects.springGraphqlResolver)
    api(libs.graphql.java)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.graphql)
    implementation(libs.graphql.java.extended.scalars)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testImplementation(libs.spring.web)
    testRuntimeOnly(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.security.core)
    testRuntimeOnly(libs.spring.webflux)
}

description =
    "Ultima Nexus JVM Auto-Configuration - GraphQL surface: registers the framework exception resolvers that " +
        "classify a failure for both the data-fetcher and subscription seams, ordered behind Spring for GraphQL's " +
        "security resolver so a method-security refusal is reported as UNAUTHORIZED or FORBIDDEN, the " +
        "ConnectionAssembler backing cursor pagination, and the subscription bridge, so a generated GraphQL " +
        "resolver needs no hand-wiring."

dependencyAnalysis {
    issues {
        onRuntimeOnly {
            exclude("org.springframework:spring-web")
        }
        onUnusedDependencies { exclude("org.springframework:spring-web") }
    }
}
