plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Command-line input transport: the CliCommandDispatcher that drives an " +
        "entity's write use cases from arguments passed on the command line, rebuilding the model from a JSON " +
        "body through the application serializer and calling the same write input ports a controller or a broker " +
        "message would. The framework-owned picocli IFactory and top-level command aggregator wire every " +
        "generated entity command group into a single one-shot runner, keeping the CLI transport independent of " +
        "the REST and messaging transports."

dependencies {
    api(projects.adapterSerializer)
    api(projects.applicationContractEvent)
    api(projects.applicationContractPatch)
    api(projects.applicationContractWritable)
    api(projects.applicationPortInputReadable)
    api(projects.applicationPortInputWritable)
    api(libs.picocli)
    api(libs.spring.context)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)
    implementation(libs.spring.beans)
    compileOnly(libs.spotbugs.annotations)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.annotationJvm)
    testImplementation(projects.applicationContractSecurity)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
