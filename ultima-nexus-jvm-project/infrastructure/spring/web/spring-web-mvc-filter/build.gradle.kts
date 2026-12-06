plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring MVC - Controller interfaces for filtered read endpoints (GET) and filtered-write endpoints (PUT/PATCH/DELETE) on the collection path."

dependencies {
    api(projects.adapterInputFilter)
    api(projects.annotationJvm)
    api(projects.applicationContractBulk)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.springWebBulk)
    api(projects.springWebPatch)
    api(libs.spring.web)
    implementation(projects.applicationContractPatch)
    implementation(projects.domainIdentifiable)
}
