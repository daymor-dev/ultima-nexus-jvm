plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Starter - Opt-in service discovery and centralized configuration: pulls in the framework's " +
        "discovery runtime plus Spring Cloud Commons and LoadBalancer, so a @CallHttp logical service name resolves " +
        "to a live registry instance and the application reads its configuration from a central source. Application " +
        "adds this starter and one registry starter (Consul, Eureka, or Kubernetes); defaults win only where the " +
        "user has not set them."

dependencies {
    api(projects.configurationSpringDiscovery)
    api(projects.discoverySpringCloud)
    api(libs.spring.boot)
    api(libs.spring.cloud.commons)
    api(libs.spring.cloud.loadbalancer)
    api(libs.spring.core)
    api(platform(libs.spring.cloud.dependencies))

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude(
                ":configuration-spring-discovery",
                ":discovery-spring-cloud",
                "org.springframework.cloud:spring-cloud-commons",
                "org.springframework.cloud:spring-cloud-starter-loadbalancer",
            )
        }
    }
}
