plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Background-Job Example - Focused Spring MVC + JPA app showing the durable background-job " +
        "queue on the blocking stack: a JobHandler rendering reports on virtual threads, enqueued idempotently, " +
        "retried with backoff, given up, recovered after a lost worker, replaced by a newer request, and listed " +
        "per report for the client."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "JobHandler")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-job:${project.version}")

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.spring.jdbc)
}
