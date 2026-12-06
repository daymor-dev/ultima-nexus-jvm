plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Starter - Adds structured JSON console logging (ECS by default) " +
        "via Spring Boot's built-in logging.structured.format encoder; no extra dependencies."

dependencies {
    api(projects.starterSpringBase)
    api(libs.spring.boot)
    api(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.context)
    testImplementation(libs.spring.test)
}

dependencyAnalysis { issues { onUnusedDependencies { exclude(":starter-spring-base") } } }
