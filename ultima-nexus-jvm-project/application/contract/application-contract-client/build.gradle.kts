plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - Typed-client contracts: the vendor-neutral ClientTransport send seam plus the " +
        "ClientRequest / ClientResponse / ClientMethod / ClientMiddleware / ClientException carriers that let a " +
        "generated consumer-facing API client run against any HTTP backend (Spring RestClient, JDK HttpClient, ...) " +
        "with no Spring or HTTP-library type in the generated code."
