plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - gRPC security: the Spring gRPC authentication interceptor that " +
        "authenticates every call with the same bearer tokens the HTTP chain accepts, enforces each secured " +
        "entity's role matrix per procedure, and denies what it was not told about."

dependencies {
    api(projects.applicationContractSecurity)
    api(projects.configurationSpringSecurityFilterChain)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.security.core)
    implementation(libs.spring.core)
    implementation(libs.spring.security.config)
    compileOnly(libs.grpc.api)
    compileOnly(libs.spring.grpc.core)
    compileOnly(libs.spring.security.oauth2.jose)
    compileOnly(libs.spring.security.oauth2.resource.server)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.grpc.api)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.grpc.server)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.grpc.core)
    testImplementation(libs.spring.security.oauth2.jose)
    testRuntimeOnly(libs.spring.security.oauth2.resource.server)
    testRuntimeOnly(libs.spring.security.web)
}
