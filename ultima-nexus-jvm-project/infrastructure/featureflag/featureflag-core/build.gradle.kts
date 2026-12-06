plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractFeatureflag)
    api(projects.applicationContractTenancy)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Feature-flag backend-neutral core: the ConfigFeatureFlagProvider " +
        "evaluating a named rule's enablement, tenant allow-list and percentage rollout, the RolloutBucket " +
        "assigning a stable bucket from the subject's targeting key so a rollout never flickers between " +
        "requests, and the TenantFlagContextFactory building the evaluation subject from the resolved tenant."
