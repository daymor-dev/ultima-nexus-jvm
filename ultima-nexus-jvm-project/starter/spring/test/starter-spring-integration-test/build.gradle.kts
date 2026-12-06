plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Integration test bundle for Spring " +
        "REST API applications with data, service, web, and exception " +
        "test support."

dependencies {
    api(projects.springDataReadableIntegrationTest)
    api(projects.springDataWritableIntegrationTest)
    api(projects.springServiceReadableIntegrationTest)
    api(projects.springServiceWritableIntegrationTest)
    api(projects.springWebMvcReadableIntegrationTest)
    api(projects.springWebMvcWritableIntegrationTest)
    api(projects.springWebMvcExceptionIntegrationTest)
    api(projects.springWebMvcException)
    api(libs.mockito.core)
    api(libs.spring.boot.data.jpa.test)
    api(libs.spring.boot.jpa.test)
    api(libs.spring.boot.webmvc.test)
    runtimeOnly(libs.h2)
    runtimeOnly(libs.json.path)
}
