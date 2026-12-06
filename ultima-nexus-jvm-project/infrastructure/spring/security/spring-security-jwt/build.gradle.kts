plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - JWT-aware SecurityContextAccessor that hydrates Principal.claims() from the bound Jwt principal."

dependencies {
    api(projects.applicationContractSecurity)
    implementation(projects.springSecurity)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.security.core)
    testImplementation(libs.spring.security.oauth2.jose)
    testImplementation(libs.spring.security.oauth2.resource.server)
}
