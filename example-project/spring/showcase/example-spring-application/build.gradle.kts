plugins { alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application) }

description = "Ultima Nexus JVM Example - Spring REST API application showcasing " + "CRUD with hexagonal architecture."

extra["featuresCovered"] = emptyList<String>()

dependencies {

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:spring-jpa-functional-test:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:starter-spring-functional-test:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.spring.security.config)
    functionalTestImplementation(libs.spring.security.web)
    functionalTestRuntimeOnly(libs.spring.boot.security)

    integrationTestImplementation("dev.daymor.ultimanexus.jvm:starter-spring-integration-test:${project.version}")

    performanceTestImplementation("dev.daymor.ultimanexus.jvm:starter-spring-performance-test:${project.version}")
    performanceTestAnnotationProcessor(libs.jmh.generator.annprocess)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
