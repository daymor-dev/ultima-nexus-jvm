plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Messaging Example - Focused annotation-driven app showing @ExposeMessaging in isolation."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateTests", "ExposeMessaging")

dependencies {
    implementation(libs.spring.cloud.stream)
    implementation(platform(libs.spring.cloud.dependencies))

    functionalTestImplementation(libs.spring.cloud.stream.test.binder)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.cloud:spring-cloud-stream-test-binder")
            exclude("org.springframework.cloud:spring-cloud-stream")
        }
    }
}
