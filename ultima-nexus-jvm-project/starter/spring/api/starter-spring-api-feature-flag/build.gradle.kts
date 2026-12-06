plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in feature flags for the servlet stack. Pulls in the @FeatureGated-aware " +
        "interceptor and the feature-flag auto-config, so an entity's @FeatureFlag closes its endpoints with " +
        "404 Not Found while the flag is off and the generated UI stops offering the gated controls. Rules live " +
        "in ultima-nexus.feature-flags.flags.<name>.* (enabled, tenants, rollout-percentage) and are re-read per " +
        "request; add the OpenFeature module to evaluate through a managed provider instead."

dependencies {
    api(projects.applicationContractFeatureflag)
    api(projects.configurationSpringFeatureflag)
    api(projects.featureflagCore)
    api(projects.springWebMvcFeatureFlag)
    api(projects.starterSpringBase)
}
