plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - The JPA part of the functional-test base: the entity-manager based database cleanup " +
        "and the Hibernate statement counter. Only a JPA entity's generated functional test uses it; the base " +
        "module itself carries no JPA type."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.hibernate.core)
    api(libs.jakarta.persistence.api)
    api(libs.spring.boot.hibernate)
    api(libs.spring.boot.test)
    api(libs.spring.context)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
}
