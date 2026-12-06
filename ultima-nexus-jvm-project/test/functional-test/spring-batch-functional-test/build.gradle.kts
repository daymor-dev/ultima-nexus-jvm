plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Batch functional test interfaces " +
        "(@BatchImport / @BatchExport file round-trip, @BatchLoad, @BatchDrain and @BatchJob run suites, " +
        "plus the Kafka broker a drained application connects to)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.spring.boot.test)
    api(libs.spring.boot.testcontainers)
    api(libs.spring.context)
    api(libs.testcontainers.kafka)
    implementation(libs.assertj.core)
    implementation(libs.awaitility)
    implementation(libs.spring.core)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
}
