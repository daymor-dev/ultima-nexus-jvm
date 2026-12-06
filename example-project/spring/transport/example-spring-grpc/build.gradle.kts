plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.feature.protobuf.codegen)
}

description =
    "Ultima Nexus JVM gRPC Example - Focused annotation-driven app showing @ExposeGrpc unary procedures and a " +
        "server-streaming collection read served from the same use-case core as the REST transport, over the " +
        "entity itself and over the SPLIT and SINGLE DTO topologies."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "PersistJpa",
        "ExposeGrpc",
        "Queryable",
        "Bulk",
        "Secured",
        "OwnedBy",
        "DtoField",
        "BusinessKey",
    )

val alignedGrpcVersion = "1.81.0"

protobufCodegenConfig { grpcVersion = alignedGrpcVersion }

dependencies {
    implementation(libs.grpc.protobuf)
    implementation(libs.grpc.stub)
    implementation(libs.protobuf.java)
    implementation(libs.spring.boot.starter.grpc.server)
    implementation(platform("io.grpc:grpc-bom:$alignedGrpcVersion"))
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.grpc.protobuf)
    functionalTestImplementation(libs.grpc.stub)
    functionalTestImplementation(libs.spring.boot.starter.grpc.client)
    functionalTestImplementation(libs.spring.boot.starter.grpc.server.test)
    functionalTestImplementation(libs.spring.grpc.core)
    functionalTestImplementation(platform("io.grpc:grpc-bom:$alignedGrpcVersion"))
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.boot:spring-boot-starter-grpc-server")
            exclude("org.springframework.boot:spring-boot-starter-grpc-client")
            exclude("org.springframework.boot:spring-boot-starter-grpc-server-test")
            exclude("io.grpc:grpc-protobuf")
        }
        onIncorrectConfiguration {
            exclude("io.grpc:grpc-stub")
        }
    }
}
