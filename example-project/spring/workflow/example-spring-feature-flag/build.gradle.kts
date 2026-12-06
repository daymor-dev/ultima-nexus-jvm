plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Feature Flag Example - A gated capability: the Order stack is declared behind a named " +
        "feature flag whose rule lives in configuration, so the same build serves the endpoints or reports 404 " +
        "for them depending on the environment, while the ungated Invoice stack stays reachable throughout."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "FeatureFlag")

dependencies {
    compileOnly("dev.daymor.ultimanexus.jvm:application-contract-featureflag:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-api-feature-flag:${project.version}")

    functionalTestImplementation(libs.assertj.core)

    performanceTestImplementation("dev.daymor.ultimanexus.jvm:starter-spring-performance-test:${project.version}")
    performanceTestAnnotationProcessor(libs.jmh.generator.annprocess)

    testImplementation(libs.assertj.core)
}
