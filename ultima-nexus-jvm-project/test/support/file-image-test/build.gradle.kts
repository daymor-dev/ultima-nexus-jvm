plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Image test support with no framework dependency: reads the pixel dimensions of a " +
        "PNG, JPEG, WebP or AVIF body, and requires the ffmpeg an @ImageRenditions test renders with."
