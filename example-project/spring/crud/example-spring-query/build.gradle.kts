plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM Query Example - Focused annotation-driven app showing @Queryable in isolation."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "Queryable", "Filter")

tasks.named<JavaCompile>("compileJava") {
    options.compilerArgs.add(
        "-Aultimanexus.application.class=dev.daymor.ultimanexus.jvm.example.spring.crud.query.QueryExampleApplication"
    )
}
