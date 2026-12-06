plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Application - Reactive output port interfaces returning java.util.concurrent.Flow.Publisher, the " +
        "vendor-neutral reactive contract a non-blocking persistence adapter fulfils."

dependencies {
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(projects.domainIdentifiable)
}
