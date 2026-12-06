plugins {
    alias(libs.plugins.feature.antora)
}

tasks.named("antora") { dependsOn(":antora-ui-ultima-nexus:antoraUIBundle") }
