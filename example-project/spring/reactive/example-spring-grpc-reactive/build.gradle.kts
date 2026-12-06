plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.feature.protobuf.codegen)
}

description =
    "Ultima Nexus JVM Reactive gRPC Example - Focused annotation-driven app showing @ExposeGrpc over a reactive " +
        "R2DBC stack: the same .proto a blocking entity publishes, with procedures that drain the service's " +
        "publisher onto the response observer under the caller's own demand."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistR2dbc", "ExposeGrpc", "Secured")

val alignedGrpcVersion = "1.81.0"

protobufCodegenConfig { grpcVersion = alignedGrpcVersion }

dependencies {
    implementation(libs.grpc.protobuf)
    implementation(libs.grpc.stub)
    implementation(libs.protobuf.java)
    implementation(libs.spring.boot.starter.grpc.server)
    implementation(platform("io.grpc:grpc-bom:$alignedGrpcVersion"))
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.grpc.protobuf)
    functionalTestImplementation(libs.grpc.stub)
    functionalTestImplementation(libs.spring.boot.starter.grpc.client)
    functionalTestImplementation(libs.spring.boot.starter.grpc.server.test)
    functionalTestImplementation(libs.spring.grpc.core)
    functionalTestImplementation(platform("io.grpc:grpc-bom:$alignedGrpcVersion"))
    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)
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
        onUnusedAnnotationProcessors {
            exclude("dev.daymor.ultimanexus.jvm:processor-java-spring-application")
        }
    }
}
