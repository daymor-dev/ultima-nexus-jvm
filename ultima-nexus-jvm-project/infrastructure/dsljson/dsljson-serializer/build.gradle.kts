plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.lombok)
}

description = "Ultima Nexus JVM Serializer - High-performance serialization implementation using DSL-JSON."

dependencies {
    api(projects.adapterSerializer)
    api(libs.dsl.json)
    implementation(projects.applicationContractFile)

    testImplementation(libs.assertj.core)
    testAnnotationProcessor(libs.dsl.json)
}

// @SuppressWarnings there scopes the exemption to the vendor's own machine-written class and leaves
tasks.named<JavaCompile>("compileTestJava") {
    options.compilerArgs.add(
        "-Adsljson.generatedmarker=@javax.annotation.processing.Generated(\"dsl_json\") " +
            "@SuppressWarnings({\"rawtypes\",\"unchecked\"})"
    )
}
