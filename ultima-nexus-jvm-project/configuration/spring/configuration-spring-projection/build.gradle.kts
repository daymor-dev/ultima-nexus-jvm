plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Projection ?fields= argument resolver, on-the-fly resolver, and registries lookup wiring."

dependencies {
    api(projects.applicationContractProjection)
    api(projects.springDataProjection)
    api(projects.springWebMvcProjection)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.webmvc)
    implementation(libs.spring.web)
    compileOnly(projects.domainIdentifiable)
    runtimeOnly(libs.spring.boot)
}
