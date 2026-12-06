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
    "Ultima Nexus JVM Application - Local account contracts: the Account record and the AccountDirectory " +
        "hook an application implements over its own account entity, the output ports of the sign-in state, " +
        "sign-in sessions and refresh-token families, the AccountPolicy and PasswordBlocklist hooks, the " +
        "AccountEvents listener, and the messages and refusals of the sign-in and refresh flows, all on " +
        "Flow.Publisher so a blocking and a reactive stack share them."
