plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractClient)
    api(projects.applicationContractSchedule)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Application - Durable background-job contracts: the JobRequest a producer enqueues, the " +
        "JobDefinition a JobHandler or ReactiveJobHandler declares (retry schedule, per-attempt deadline, " +
        "concurrency, key policy), the Job status record a client reads, the JobQueuePort and its Flow-based peer " +
        "producers and clients call, and the JobStorePort a relational or reactive backend implements with claim, " +
        "lease, retry, give-up and restart-recovery transitions."
