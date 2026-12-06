plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux - Wire-level emission of RFC 9745 Deprecation, RFC 8594 Sunset and " +
        "RFC 8288 Link successor-version response headers on the reactive stack, driven by a @DeprecatedApi " +
        "marker the code generator stamps on every reactive controller whose entity carries " +
        "@ApiMeta(deprecated = true). The WebFilter peer of the servlet interceptor: no servlet type reaches a " +
        "reactive classpath."

dependencies {
    api(libs.reactor.core)
    api(libs.spring.web)
    api(libs.spring.webflux)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.spring.context)
}
