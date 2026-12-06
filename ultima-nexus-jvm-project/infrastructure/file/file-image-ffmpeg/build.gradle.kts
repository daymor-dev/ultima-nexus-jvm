plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - ffmpeg image renderer: the FfmpegImageRenditions that fulfils the " +
        "vendor-neutral ImageRenditionPort by running ffmpeg as a separate, fenced process - local files and image " +
        "demuxers only, a decode-size bound, metadata stripped, a hard timeout - to crop, scale and encode the " +
        "renditions an @ImageRenditions attachment declares (WebP, JPEG, PNG or AVIF). Needs ffmpeg 8 or later on " +
        "the host to read HEIC and AVIF uploads."

dependencies {
    "integrationTestImplementation"(projects.fileImageTest)
    api(projects.applicationContractFile)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestRuntimeOnly"(libs.junit.jupiter.engine)
    implementation(projects.annotationJvm)
    implementation(projects.applicationException)
    implementation(projects.processRunner)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
