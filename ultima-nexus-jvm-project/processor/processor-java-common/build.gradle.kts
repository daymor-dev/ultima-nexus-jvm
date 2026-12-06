plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.test.test.fixtures)
}

description = "Ultima Nexus JVM Processor Common - Shared utilities for annotation processors."

dependencies {
    api(projects.annotationJvm)
    api(projects.processorSourceModel)
    api(libs.javapoet)
    implementation(projects.domainIdentifiable)

    integrationTestImplementation(libs.assertj.core)
    integrationTestImplementation(libs.jspecify)

    testImplementation(projects.accountStore) { isTransitive = false }
    testImplementation(projects.eventOutbox) { isTransitive = false }
    testImplementation(projects.featureflagStore) { isTransitive = false }
    testImplementation(projects.pgvectorCore) { isTransitive = false }
    testImplementation(projects.processorSourceJavac)
    testImplementation(projects.springStatemachineHistory) { isTransitive = false }
    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testRuntimeOnly(projects.r2dbcAiQuota) { isTransitive = false }
    testRuntimeOnly(projects.r2dbcHistory) { isTransitive = false }
    testRuntimeOnly(projects.springHistoryJpa) { isTransitive = false }
    testRuntimeOnly(projects.springJob) { isTransitive = false }
    testRuntimeOnly(projects.springPrivacyJpa) { isTransitive = false }
    testRuntimeOnly(projects.springSagaJpa) { isTransitive = false }
    testRuntimeOnly(projects.springWebhook) { isTransitive = false }
    testFixturesApi(projects.processorSourceModel)

    testFixturesApi(libs.javapoet)
    testFixturesImplementation(libs.mockito.core)
    testFixturesCompileOnly(libs.jspecify)
}
