plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - File-storage family: aggregates every @StoreFile backend leaf (local filesystem " +
        "and S3) the ffmpeg renderer behind @ImageRenditions and the one behind audio renditions, so a consumer adopts the whole file-attachment " +
        "capability with one dependency. A consumer " +
        "normally picks ONE backend leaf; this family is for build setups that select the store per environment."

dependencies {
    api(projects.starterSpringFileAudioFfmpeg)
    api(projects.starterSpringFileImageFfmpeg)
    api(projects.starterSpringFileLocal)
    api(projects.starterSpringFileS3)
}
