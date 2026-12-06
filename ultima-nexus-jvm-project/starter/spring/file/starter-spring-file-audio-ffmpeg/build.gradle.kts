plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Audio renditions rendered by ffmpeg. One dependency for AudioRenditionDerivation: " +
        "the neutral AudioRenditionPort the derivation calls, its Spring wiring, and the ffmpeg renderer that checks " +
        "an upload is audio and encodes each streamable AAC-in-MP4 rendition in a fenced child process, bounded in " +
        "time, input duration and output size. Needs ffmpeg and ffprobe on the host; point " +
        "ultima-nexus.file.audio.ffmpeg.executable at ffmpeg when it is not on the PATH. Add it beside the storage " +
        "starter (starter-spring-file-local or -s3)."

dependencies {
    api(projects.applicationContractFile)
    api(projects.configurationSpringFile)
    runtimeOnly(projects.fileAudioFfmpeg)
}
