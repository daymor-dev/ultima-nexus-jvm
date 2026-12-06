plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - OpenAPI spec, Vary and RFC 9745/8594/8288 deprecation header FT interfaces."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.swagger.models.jakarta)
    implementation(libs.assertj.core)
    implementation(libs.spring.web)
    implementation(libs.swagger.parser.core) { exclude(group = "io.swagger.core.v3", module = "swagger-models") }
    implementation(libs.swagger.parser.v3) {
        exclude(group = "io.swagger.core.v3", module = "swagger-core")
        exclude(group = "io.swagger.core.v3", module = "swagger-models")
    }
    compileOnly(libs.jspecify)
    runtimeOnly(libs.swagger.core.jakarta)
}
