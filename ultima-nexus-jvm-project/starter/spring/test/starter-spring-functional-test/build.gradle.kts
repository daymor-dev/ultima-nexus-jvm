plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Functional test bundle for Spring " +
        "REST API applications with full-stack CRUD and exception " +
        "test support using Testcontainers."

dependencies {
    api(projects.springReadableFunctionalTest)
    api(projects.springWritableFunctionalTest)
    api(projects.springPaginationFunctionalTest)
    api(projects.springExceptionFunctionalTest)
    api(libs.spring.boot.test)
    api(projects.springWebMvcException)
    api(libs.spring.boot.resttestclient)
    runtimeOnly(libs.json.path)
}
