plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Spring Batch job backend: the SpringBatchJobPort that fulfils the " +
        "vendor-neutral BatchJobPort by resolving a named Spring Batch Job from the context, launching it with " +
        "the JobOperator over the file coordinates carried as JobParameters, and mapping the resulting " +
        "JobExecution back to a BatchJobResult."

dependencies {
    api(projects.applicationContractBatch)
    api(libs.spring.batch.core)
    api(libs.spring.beans)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
