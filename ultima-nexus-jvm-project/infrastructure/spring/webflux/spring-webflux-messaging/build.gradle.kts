plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive message-driven input: ReactiveMessageCommandDispatcher turns an " +
        "inbound EventMessage into the matching reactive write use case (save / update / delete), " +
        "ReactivePatchCommandDispatcher and ReactiveBulkCommandDispatcher into the patch and body-driven bulk ones, " +
        "through the entity's reactive input ports, returning a Mono<Void> so a Spring Cloud Stream " +
        "Function<Flux<Message>, Mono<Void>> binding drives it non-blockingly. Broker-neutral - the generated function beans bind it to a destination, so " +
        "Kafka or RabbitMQ is a runtime binder choice."

dependencies {
    api(projects.adapterSerializer)
    api(projects.applicationContractEvent)
    api(projects.applicationContractPatch)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractWritable)
    api(projects.applicationPortInputReactive)
    api(projects.eventConsumerMessaging)
    api(libs.reactor.core)
    api(libs.spring.context)
    implementation(projects.annotationJvm)
    implementation(projects.applicationContractBulk)
    implementation(projects.applicationContractReadable)
    implementation(projects.applicationContractTenancy)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)
    implementation(libs.spring.messaging)
    implementation(libs.spring.tx)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
