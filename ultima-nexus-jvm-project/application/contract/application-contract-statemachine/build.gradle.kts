plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - Vendor-neutral state-machine contracts: the immutable TransitionTable that " +
        "evaluates an entity's (state, event) -> state graph, the TransitionResult carrier, and the StateTransition " +
        "request, decoupling the generated guarded-transition code from any concrete state-machine engine."
