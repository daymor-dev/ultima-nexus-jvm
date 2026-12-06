plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Processor Spring Hibernate - Hibernate-aware CRUD and application code generation."

dependencies {
    api(projects.processorJavaSpringApplication)
    api(projects.processorJavaSpringStack)
    runtimeOnly(projects.processorJavaHibernate)

    integrationTestImplementation(testFixtures(projects.processorJavaCommon))
    integrationTestImplementation(libs.assertj.core)
    integrationTestCompileOnly(libs.jspecify)
    integrationTestRuntimeOnly(projects.applicationContractProjection)
    integrationTestRuntimeOnly(projects.processorJavaHibernate)
    integrationTestRuntimeOnly(projects.processorJavaSpringTest)
    integrationTestRuntimeOnly(libs.jspecify)

    testImplementation(libs.assertj.core)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude(":processor-java-spring-application", ":processor-java-spring-stack")
        }
        onUsedTransitiveDependencies { severity("ignore") }
    }
}
