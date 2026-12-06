plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractSecurity)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Change-feed contracts: the ChangeEvent a client receives, the " +
        "ChangeFeedPort a subscriber connects to as a Flow.Publisher, and the ChangeFeedPublisher seam " +
        "the framework pushes committed changes into for the vendor-neutral live change-feed surface."
