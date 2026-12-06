plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Request factory and RestClient builders for the framework's blocking HTTP " +
        "clients: routes a cleartext http:// call to an HTTP/1.1 JDK client so it never attempts the deprecated h2c " +
        "upgrade, while https:// keeps the HTTP/2 client Spring Boot configures, with Boot's timeouts, SSL bundle and " +
        "redirect settings on both, and applies every RestClientCustomizer last so the application's own wins."

dependencies {
    api(libs.spring.boot.http.client)
    api(libs.spring.boot.restclient)
    api(libs.spring.web)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
