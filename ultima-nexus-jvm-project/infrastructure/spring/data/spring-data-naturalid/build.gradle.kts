plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring Data - Spring Data fragment for the business-key (natural-id) lookup, loading through " +
        "Hibernate's bySimpleNaturalId so the read benefits from the natural-id cache."

dependencies {
    api(projects.applicationPortOutputReadable)
    api(libs.jakarta.persistence.api)
    implementation(projects.domainIdentifiable)
    implementation(libs.hibernate.core)
    implementation(libs.spring.orm)
    implementation(libs.spring.tx)
    runtimeOnly(libs.spring.data.jpa)
}
