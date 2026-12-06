plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.feature.protobuf.codegen)
}

description =
    "Ultima Nexus JVM Tenancy Example - A multi-tenant SaaS app: every entity is " +
        "@TenantScoped and the tenant runtime is enabled globally, showing row-level isolation end-to-end on " +
        "every transport, gRPC included."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "TenantScoped",
        "Cached",
        "Events",
        "GenerateFrontend",
        "Queryable",
        "ExposeStream",
        "Export",
        "GenerateClient",
        "ExposeGraphQl",
        "ExposeCli",
        "ExposeMessaging",
        "Relationship",
        "StoreFile",
        "ExposeGrpc",
        "Action",
        "Schedule",
    )

val alignedGrpcVersion = "1.81.0"

protobufCodegenConfig { grpcVersion = alignedGrpcVersion }

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-job:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:cli:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-cli:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-frontend:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:export-csv:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-api-openapi:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-cache-caffeine:${project.version}")
    implementation(libs.grpc.protobuf)
    implementation(libs.grpc.stub)
    implementation(libs.protobuf.java)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.grpc.server)
    implementation(libs.spring.cloud.stream)
    implementation(libs.vaadin.flow.server)
    implementation(libs.vaadin.spring.boot.starter)
    implementation(platform("io.grpc:grpc-bom:$alignedGrpcVersion"))
    implementation(platform(libs.spring.cloud.dependencies))
    compileOnly(libs.vaadin.browserless.test.spring)
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-messaging:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-tenancy:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    runtimeOnly(libs.spring.boot.starter.graphql)

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-event:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:client-transport-rest:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.grpc.protobuf)
    functionalTestImplementation(libs.grpc.stub)
    functionalTestImplementation(libs.picocli)
    functionalTestImplementation(libs.spring.boot.starter.grpc.client)
    functionalTestImplementation(libs.spring.boot.starter.grpc.server.test)
    functionalTestImplementation(libs.spring.cloud.stream.test.binder)
    functionalTestImplementation(libs.spring.graphql.test)
    functionalTestImplementation(libs.spring.grpc.core)
    functionalTestImplementation(libs.spring.messaging)
    functionalTestImplementation(platform("io.grpc:grpc-bom:$alignedGrpcVersion"))
    functionalTestRuntimeOnly(libs.aspectjweaver)
    functionalTestRuntimeOnly(libs.micrometer.observation)
    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
    functionalTestRuntimeOnly(libs.vaadin.flow.server)

    testImplementation(libs.assertj.core)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.boot:spring-boot-starter-actuator")
            exclude("org.springframework.cloud:spring-cloud-stream")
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
