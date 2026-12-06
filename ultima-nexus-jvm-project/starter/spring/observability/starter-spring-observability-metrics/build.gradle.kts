plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Starter - Opt-in Prometheus metrics: pulls in Actuator and the Micrometer Prometheus " +
        "registry so the framework's observation timer, per-operation business metrics, and backend health are " +
        "exposed at /actuator/prometheus in OpenMetrics, and sets exemplar-friendly defaults so a metric sample " +
        "links to its trace when the tracing starter is also present. Application adds this starter; defaults win " +
        "only where the user has not set them."

dependencies {
    api(projects.starterSpringBase)
    api(libs.micrometer.registry.prometheus)
    api(libs.spring.boot)
    api(libs.spring.boot.starter.actuator)
    api(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude(
                ":starter-spring-base",
                "io.micrometer:micrometer-registry-prometheus",
                "org.springframework.boot:spring-boot-starter-actuator",
            )
        }
    }
}
