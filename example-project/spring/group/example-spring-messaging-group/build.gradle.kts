plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Messaging Group Example - Cross-feature app composing @Bulk, @Events, and " +
        "@ExposeMessaging: JPA-persisted bulk commands and after-commit domain events cooperating over the " +
        "message transport."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateTests", "Bulk", "Events", "ExposeMessaging", "BusinessKey")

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
