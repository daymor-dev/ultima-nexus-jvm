plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Spring Cloud discovery backend: the DiscoveryClientServiceResolver and its " +
        "reactive peer that fulfil the vendor-neutral ServiceResolverPort by asking a Spring Cloud DiscoveryClient " +
        "which instances currently serve a logical name, so any registry it supports (Consul, Eureka, Kubernetes) " +
        "resolves a @CallHttp service without regenerating code."

dependencyAnalysis {
    issues {
        onRuntimeOnly {
            exclude("org.springframework:spring-core")
        }
    }
}

dependencies {
    api(projects.applicationContractDiscovery)
    api(libs.spring.cloud.commons)
    api(platform(libs.spring.cloud.dependencies))
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    implementation(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
