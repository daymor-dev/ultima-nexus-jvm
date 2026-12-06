plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Spring-bean-aware Jakarta Bean Validation (LocalValidatorFactoryBean) " +
        "with runtime toggle, and the CommandValidator the generated message consumers and command-line commands " +
        "check their models with."

dependencies {
    api(projects.applicationContractWritable)
    api(libs.jakarta.validation.api)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.beanValidation)
    runtimeOnly(libs.hibernate.validator)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.core)
    runtimeOnly(libs.tomcat.embed.el)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
}
