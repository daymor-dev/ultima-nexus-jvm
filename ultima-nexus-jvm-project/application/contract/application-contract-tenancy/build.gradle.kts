plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Multi-tenancy contracts: TenantContext per-thread holder, " +
        "TenantIdentifierResolver + TenantResolutionSource ports, and the TenantStrategy enum for the " +
        "vendor-neutral tenancy port surface."
