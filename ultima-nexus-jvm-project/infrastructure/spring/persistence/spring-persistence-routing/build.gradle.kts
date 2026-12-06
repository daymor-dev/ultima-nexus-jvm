plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Read-replica routing persistence backend: a routing datasource over Spring " +
        "Framework's AbstractRoutingDataSource, a thread-local routing hint, and a read-routing PersistenceBehavior " +
        "that sends side-effect-free reads to the replica while writes go to the primary."

dependencies {
    api(projects.applicationContractPersistence)
    api(libs.spring.jdbc)
    implementation(libs.spring.tx)
    compileOnly(libs.spotbugs.annotations)
    runtimeOnly(libs.spring.context)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
