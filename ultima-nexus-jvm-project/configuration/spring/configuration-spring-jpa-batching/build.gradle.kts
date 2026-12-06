plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Sets Hibernate JDBC batching defaults (batch_size, order_inserts, order_updates, batch_versioned_data)."

dependencies {
    api(libs.spring.boot)
    api(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.spring.core)
}
