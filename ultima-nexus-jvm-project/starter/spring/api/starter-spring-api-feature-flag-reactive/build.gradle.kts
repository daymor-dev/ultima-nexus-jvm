plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in feature flags for the reactive stack. The WebFlux peer of the servlet " +
        "feature-flag starter: pulls in the @FeatureGated-aware WebFilter, the reactive tenant propagation the " +
        "gate evaluates against, and the feature-flag auto-config, so a gated reactive endpoint answers 404 Not " +
        "Found while its flag is off. Kept separate from the servlet starter so a reactive application never " +
        "needs Spring MVC or the Servlet API on its classpath."

dependencies {
    api(projects.applicationContractFeatureflag)
    api(projects.configurationSpringFeatureflag)
    api(projects.featureflagCore)
    api(projects.springTenancyReactive)
    api(projects.springWebfluxFeatureFlag)
}
