plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - GraphQL contracts: the neutral GraphQlError classification a resolver " +
        "reports failures through, the Connection/Edge/PageInfo cursor-pagination shape with its clamped " +
        "ConnectionRequest, and the BatchLoaderPort that keeps a relationship field from issuing N+1 queries."
