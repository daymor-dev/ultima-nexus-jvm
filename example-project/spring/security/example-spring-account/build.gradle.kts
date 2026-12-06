plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Account Example - Username and password accounts on Spring MVC and JDBC with one " +
        "dependency: sign-in, rotating refresh tokens with reuse detection, registration with a mailed code, " +
        "password reset and change, address change with a report link, step-up before a deletion, the browser " +
        "cookie carrier, and the deletion of the rows the account owns."

dependencies {
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-account:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:account-store:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-account:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-notification:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-security:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:configuration-spring-account:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:spring-account-functional-test:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.spring.jdbc)
}

tasks.named<JavaCompile>("compileJava") { options.compilerArgs.add("-Aultimanexus.migration.frameworkTables=account") }

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "Secured", "OwnedBy", "LocalAccount")
