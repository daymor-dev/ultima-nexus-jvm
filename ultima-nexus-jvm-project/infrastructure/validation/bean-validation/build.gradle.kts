plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Bean Validation for the transports that receive their payload outside a " +
        "REST controller: BeanValidation checks a gRPC request body, and BeanCommandValidation a message consumer's " +
        "or a command-line command's model, against the groups the REST surface validates the same body against, " +
        "reporting a violation as the framework's InvalidInputException naming each offending field."

dependencies {
    api(projects.applicationContractWritable)
    api(libs.jakarta.validation.api)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.hibernate.validator)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.tomcat.embed.el)
}
