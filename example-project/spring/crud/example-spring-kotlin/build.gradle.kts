plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM Kotlin Example - Kotlin-authored entity generating the full Java CRUD stack."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "Queryable",
        "GenerateTests",
        "Secured",
        "BusinessKey",
        "Patch",
        "GenerateEntity",
        "CrudApi",
    )

dependencies { ksp(projects.processorKotlinStack) }

ksp {
    arg(
        "ultimanexus.application.class",
        "dev.daymor.ultimanexus.jvm.example.spring.crud.kotlin.KotlinExampleApplication",
    )
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}
