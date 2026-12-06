plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationException)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Feature-flag contracts: the FeatureFlagPort and " +
        "ReactiveFeatureFlagPort evaluation seams, the FlagContext carrying the targeting key and " +
        "tenant a decision is made against, the FlagDecision reporting whether a capability is on " +
        "and why, and the FlagRule describing a named flag's enablement, tenant scoping and " +
        "percentage rollout for the vendor-neutral feature-flag surface."
