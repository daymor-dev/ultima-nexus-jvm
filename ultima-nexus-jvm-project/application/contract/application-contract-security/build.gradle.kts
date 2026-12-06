plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractWritable)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Security contracts: Principal record, SecurityContextAccessor SPI, FieldAuthorizer SPI, RestrictedFieldRegistry SPI."
