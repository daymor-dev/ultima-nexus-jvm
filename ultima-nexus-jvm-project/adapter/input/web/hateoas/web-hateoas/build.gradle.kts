plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Web - Vendor-neutral HATEOAS response-decoration contracts: LinkContribution SPI and the LinkBag container generated controllers translate into the active hypermedia format."

dependencies {
    api(projects.domainIdentifiable)

    testImplementation(libs.assertj.core)
}
