plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Starter - One dependency for a generated API gateway: pulls in the reactive Spring Cloud " +
        "Gateway server alongside the framework's service-discovery runtime, so a @GenerateGateway application " +
        "routes each declared path prefix to a logical backend service resolved through the registry. Reactive by " +
        "design — a gateway spends its life waiting on downstream I/O."

dependencies {
    api(projects.starterSpringServiceDiscovery)
    api(libs.spring.boot.starter.webflux)
    api(libs.spring.cloud.gateway.server.webflux)
    api(platform(libs.spring.cloud.dependencies))
}

dependencyAnalysis {
    issues {
        onRuntimeOnly {
            exclude("org.springframework.cloud:spring-cloud-gateway-server-webflux")
        }
        onUnusedDependencies {
            exclude(
                ":starter-spring-service-discovery",
                "org.springframework.boot:spring-boot-starter-webflux",
                "org.springframework.cloud:spring-cloud-gateway-server-webflux",
            )
        }
    }
}
