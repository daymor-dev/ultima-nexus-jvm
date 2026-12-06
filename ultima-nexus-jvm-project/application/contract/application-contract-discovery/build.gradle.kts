plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - Service-discovery contracts: the ServiceResolverPort / " +
        "ReactiveServiceResolverPort resolution seam and the vendor-neutral ServiceInstance carrier plus " +
        "InstanceSelector load-balancing strategy that turn a logical service name into a callable base URL."
