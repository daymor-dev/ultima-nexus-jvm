plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Resilience Example - A bounded capability: the Reservation stack is declared behind a named " +
        "concurrency policy whose limit and call budget live in configuration, so a saturated application sheds " +
        "load with 503 instead of queueing without bound, while the unbounded Ledger stack stays unthrottled."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "Resilience")

dependencies {
    compileOnly("dev.daymor.ultimanexus.jvm:application-contract-resilience:${project.version}")

    functionalTestImplementation(libs.assertj.core)

    performanceTestImplementation("dev.daymor.ultimanexus.jvm:starter-spring-performance-test:${project.version}")
    performanceTestAnnotationProcessor(libs.jmh.generator.annprocess)

    testImplementation(libs.assertj.core)
}
