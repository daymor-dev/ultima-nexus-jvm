plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM DSL-JSON Security - field-level @RestrictedField adapter for DSL-JSON: " +
        "wraps the runtime-discovered per-DTO writer/reader to mask unauthorized reads and reject unauthorized writes."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractSecurity)
    api(projects.dsljsonSerializer)
    api(libs.dsl.json)
    implementation(projects.adapterSerializer)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
}
