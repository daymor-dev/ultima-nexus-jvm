plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - JDK HttpClient typed-client transport: the JdkHttpClientTransport that fulfils " +
        "the vendor-neutral ClientTransport with only the JDK java.net.http.HttpClient and a pluggable ClientCodec, so " +
        "a generated typed client runs in a standalone or multi-repo consumer with no Spring and no pinned JSON library."

dependencies {
    api(projects.applicationContractClient)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
