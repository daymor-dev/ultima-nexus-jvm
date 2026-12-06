plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the command-line runtime: the framework-owned picocli " +
        "IFactory that resolves generated command beans through the Spring context, and the one-shot " +
        "CommandLineRunner that assembles every generated entity command group under the top-level application " +
        "command and runs it when command-line arguments are present, all gated on ultima-nexus.cli.enabled " +
        "(default true)."

dependencies {
    api(projects.applicationContractEvent)
    api(libs.picocli)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.cli)
    compileOnly(libs.spotbugs.annotations)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
