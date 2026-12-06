plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Application - Reactive input port interfaces returning java.util.concurrent.Flow.Publisher, the " +
        "use-case entry points a reactive application service implements by delegating to the matching reactive output " +
        "ports, keeping the reactive core free of any web or persistence framework."

dependencies {
    api(projects.applicationContractBulk)
    api(projects.applicationContractFilter)
    api(projects.applicationContractLink)
    api(projects.applicationContractPagination)
    api(projects.applicationContractPatch)
    api(projects.applicationContractReadable)
    api(projects.applicationContractSecurity)
    api(projects.applicationPortOutputReactive)
    api(projects.domainIdentifiable)
    implementation(projects.applicationException)
}
