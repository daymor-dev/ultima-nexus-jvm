plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Micrometer ObservationHandler that emits structured SLF4J entry/exit/error records on every framework or Spring Boot HTTP observation, plus once-per-request correlation-id and authenticated-user MDC servlet filters."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractLogging)
    api(projects.applicationContractSecurity)
    api(libs.micrometer.observation)
    api(libs.spring.web)
    implementation(libs.jakarta.servlet.api)
    implementation(libs.micrometer.commons)
    implementation(libs.slf4j.api)
    compileOnly(libs.spring.context)

    testImplementation(libs.aspectjweaver)
    testImplementation(libs.assertj.core)
    testImplementation(libs.byte.buddy)
    testImplementation(libs.logback.classic)
    testImplementation(libs.logback.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testCompileOnly(libs.spring.context)
    testRuntimeOnly(libs.spring.context)
}
