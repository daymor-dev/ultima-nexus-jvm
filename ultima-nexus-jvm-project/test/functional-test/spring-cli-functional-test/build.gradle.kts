plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - CLI functional test support " +
        "(the in-process command-tree harness plus the command-line write assertion suite)."

dependencies {
    api(libs.junit.jupiter.api)
    api(libs.picocli)
    api(libs.spring.context)
    api(libs.spring.jdbc)
    implementation(projects.cli)
    compileOnly(libs.jspecify)
}
