plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers a DslJsonCustomizer that adds writers " +
        "for OffsetPage / CursorPage / PageRequest so DSL-JSON can serialise framework pagination responses."

dependencies {
    api(projects.applicationContractPagination)
    api(projects.dsljsonSerializer)
    api(libs.dsl.json)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.dsljsonPagination)

    testRuntimeOnly(libs.logback.classic)
}
