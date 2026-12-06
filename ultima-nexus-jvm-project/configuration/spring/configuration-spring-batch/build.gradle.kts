plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the batch runtime: the SpringBatchJobPort that fulfils the " +
        "vendor-neutral BatchJobPort, wired over the context's JobOperator, plus Spring Batch's own auto-configured " +
        "infrastructure, all gated on ultima-nexus.batch.enabled (default true)."

dependencies {
    api(projects.applicationContractBatch)
    api(libs.spring.batch.core)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(projects.springBatchJob)
    compileOnly(projects.applicationContractFile)
    compileOnly(projects.springBatchFile)
    runtimeOnly(libs.spring.boot.batch)

    testImplementation(projects.applicationContractFile)
    testImplementation(projects.springBatchFile)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
