plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring MVC - Wire-level emission of RFC 9745 Deprecation, RFC 8594 Sunset, " +
        "and RFC 8288 Link successor-version response headers, driven by an @DeprecatedApi annotation " +
        "the framework's code generator stamps on every controller class whose entity carries " +
        "@ApiMeta(deprecated = true)."

dependencies {
    api(libs.jakarta.servlet.api)
    api(libs.spring.webmvc)
    implementation(libs.spring.web)

    testImplementation(libs.assertj.core)
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.mockito.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
