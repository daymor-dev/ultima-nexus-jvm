plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - ffmpeg audio renderer: the FfmpegAudioRenditions that fulfils the " +
        "vendor-neutral AudioRenditionPort by running ffprobe and ffmpeg as separate, fenced processes - local " +
        "files and audio demuxers only, a bound on the input's duration and on each rendition's size, metadata " +
        "stripped unless kept, a hard timeout - to encode the AAC-in-MP4 renditions an @AudioRenditions " +
        "derivation declares, with the index at the front of the file so they stream."

dependencies {
    api(projects.applicationContractFile)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.junit.jupiter.params)
    "integrationTestRuntimeOnly"(libs.junit.jupiter.engine)
    implementation(projects.annotationJvm)
    implementation(projects.applicationException)
    implementation(projects.processRunner)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
