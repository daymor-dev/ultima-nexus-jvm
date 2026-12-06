plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Micrometer observation aspect and convention applying framework-standard naming and tagging, plus per-entity @Logged tag propagation for the framework's logging observation handler."

dependencies {
    api(projects.applicationContractMetrics)
    api(libs.aspectjweaver)
    api(libs.micrometer.commons)
    api(libs.micrometer.core)
    api(libs.micrometer.observation)
    implementation(projects.annotationJvm)
    implementation(projects.applicationContractLogging)

    testImplementation(libs.assertj.core)
    testImplementation(libs.micrometer.observation.test)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
