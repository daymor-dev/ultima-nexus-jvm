plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Vendor-neutral broker support shared by every external event backend: " +
        "DefaultEventMessageMapper flattens an EntityEvent into the serialized EventMessage wire shape using the " +
        "application's chosen serializer, so Kafka, RabbitMQ, and the outbox relay reuse one mapping."

dependencies {
    api(projects.adapterSerializer)
    api(projects.applicationContractEvent)
    implementation(projects.domainIdentifiable)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
