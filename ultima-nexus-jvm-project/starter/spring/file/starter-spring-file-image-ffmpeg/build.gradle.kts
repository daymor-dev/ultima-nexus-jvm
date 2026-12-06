plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Image renditions rendered by ffmpeg. One dependency for @ImageRenditions: the " +
        "neutral ImageRenditionPort the generated derivations call, its Spring wiring, and the ffmpeg renderer that " +
        "crops, scales and encodes each rendition in a fenced child process. Needs ffmpeg on the host - 8 or later " +
        "to read HEIC and AVIF uploads; point ultima-nexus.file.image.ffmpeg.executable at it when it is not on the " +
        "PATH. Add it beside the storage starter (starter-spring-file-local or -s3)."

dependencies {
    api(projects.applicationContractFile)
    api(projects.configurationSpringFile)
    runtimeOnly(projects.fileImageFfmpeg)
}
