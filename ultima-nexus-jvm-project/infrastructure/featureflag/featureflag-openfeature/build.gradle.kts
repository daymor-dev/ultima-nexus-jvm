plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractFeatureflag)
    api(libs.openfeature.sdk)
    implementation(libs.slf4j.api)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Managed feature-flag backend over the OpenFeature standard: the " +
        "OpenFeatureFlagProvider evaluating the neutral FeatureFlagPort through an OpenFeature client, so any " +
        "vendor shipping an OpenFeature provider - Unleash, LaunchDarkly, ConfigCat, GO Feature Flag - becomes " +
        "a usable backend without the framework naming one."
