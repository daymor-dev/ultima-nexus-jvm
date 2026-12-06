plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM AI Example - Focused annotation-driven app showing @CallAi model enrichment."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "CallAi")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-ai:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-ai:${project.version}")
}

val verifyNoMilestoneSpring by
    tasks.registering {
        group = "verification"
        description = "Fails if org.springframework.* resolves to a milestone or RC in the runtimeClasspath."
        val resolved =
            configurations.named("runtimeClasspath").flatMap { configuration ->
                provider {
                    configuration.incoming.resolutionResult.allComponents
                        .mapNotNull { it.moduleVersion }
                        .filter { it.group.startsWith("org.springframework") }
                        .filter { Regex("-(M|RC)\\d").containsMatchIn(it.version) }
                        .map { "${it.group}:${it.name}:${it.version}" }
                        .sorted()
                }
            }
        doLast {
            val milestones = resolved.get()
            check(milestones.isEmpty()) {
                "Spring milestone/RC artifacts on the runtimeClasspath (a stable Boot line is required):\n" +
                    milestones.joinToString("\n") { "  $it" }
            }
        }
    }

tasks.named("check") { dependsOn(verifyNoMilestoneSpring) }
