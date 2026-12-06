plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Message-driven input: MessageCommandDispatcher turns an inbound EventMessage " +
        "into the matching write use case (save / update / delete) through the entity's input ports, reusing the " +
        "application's serializer to rebuild the model. Broker-neutral - the generated consumer beans bind it to a " +
        "Spring Cloud Stream destination, so Kafka or RabbitMQ is a runtime binder choice."

dependencies {
    api(projects.adapterSerializer)
    api(projects.annotationJvm)
    api(projects.applicationContractAction)
    api(projects.applicationContractBulk)
    api(projects.applicationContractEvent)
    api(projects.applicationContractLink)
    api(projects.applicationContractPatch)
    api(projects.applicationContractWritable)
    api(projects.applicationPortInputBulk)
    api(projects.applicationPortInputReadable)
    api(projects.applicationPortInputWritable)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)
    implementation(libs.slf4j.api)
    implementation(libs.spring.messaging)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(projects.applicationContractSecurity)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
