plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractLogging)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(projects.applicationException)
    api(libs.grpc.api)
    api(libs.grpc.stub)
    implementation(projects.applicationContractHttp)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - gRPC service support: the GrpcErrorMapper classifying a framework exception " +
        "into the standard gRPC status a generated client understands, the GrpcIdCodec converting an entity " +
        "identifier between its key type and the text a protobuf message carries it as, the GrpcPublisherPump " +
        "streaming a reactive publisher to a response observer under the caller's own demand, and the " +
        "GrpcBatchCollector gathering a client-streamed request into the batch a bulk use case accepts, and the " +
        "GrpcTenantInterceptor binding each call's tenant around every callback of the call."
