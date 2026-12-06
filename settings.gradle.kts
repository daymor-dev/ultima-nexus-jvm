import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

pluginManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        gradlePluginPortal()
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("androidx\\..*")
                includeGroupByRegex("com\\.google\\.testing\\.platform")
            }
        }
    }
}

dependencyResolutionManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        google {
            content {
                includeGroupByRegex("androidx\\..*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google\\.testing\\.platform")
            }
        }
    }
}

plugins {
    id("dev.daymor.ultimanexus.jvm.gradle.bundle.ultima-nexus-jvm-settings") version "0.9.0"
}

val examplesFromSource = providers.gradleProperty("examples.frameworkFromSource").map(String::toBoolean).getOrElse(false)
val frameworkGroup = providers.gradleProperty("groupId").orElse("")

gradle.settingsEvaluated {
    val examplePaths = sortedSetOf<String>()
    val exampleSourceDirs = sortedSetOf<String>()
    val frameworkProjectPaths = linkedMapOf<String, String>()

    fun collect(descriptor: ProjectDescriptor) {
        descriptor.children.forEach { child ->
            val isExample = generateSequence(child.projectDir.parentFile) { it.parentFile }.any { it.name == "example-project" }
            if (isExample) {
                examplePaths.add(child.path)
                exampleSourceDirs.add(child.projectDir.resolve("src/main/java").relativeTo(rootDir).invariantSeparatorsPath)
            } else {
                frameworkProjectPaths[child.name] = child.path
            }
            collect(child)
        }
    }
    collect(rootProject)

    val examplePathList = examplePaths.joinToString(",")
    val exampleSourceDirList = exampleSourceDirs.joinToString(",")
    val group = frameworkGroup.get()
    val fromSource = examplesFromSource
    val frameworkPaths = LinkedHashMap(frameworkProjectPaths)
    val examples = LinkedHashSet(examplePaths)
    val bomProjectName = "ultima-nexus-jvm-bom"
    val bomPath = frameworkProjectPaths[bomProjectName]
    val publishedModuleCandidatePaths = frameworkProjectPaths.values.filter { it != bomPath }.joinToString(",")

    gradle.lifecycle.beforeProject {
        if (path == ":") {
            extra["framework.examplePaths"] = examplePathList
            extra["framework.exampleSourceDirs"] = exampleSourceDirList
            extra["framework.bomPath"] = bomPath.orEmpty()
            extra["framework.publishedModuleCandidatePaths"] = publishedModuleCandidatePaths
        }
        if (path == bomPath) {
            extra["framework.publishedModuleCandidatePaths"] = publishedModuleCandidatePaths
        }
        if (fromSource && path in examples) {
            configurations.configureEach {
                resolutionStrategy.dependencySubstitution {
                    val substitutions = this
                    all {
                        val frameworkPath = (requested as? ModuleComponentSelector)
                            ?.takeIf { it.group == group }
                            ?.let { frameworkPaths[it.module] }
                        if (frameworkPath != null) {
                            useTarget(substitutions.project(frameworkPath), "framework built from source")
                        }
                    }
                }
            }
        }
    }

    gradle.lifecycle.afterProject {
        if (path in frameworkPaths.values) {
            val published = pluginManager.hasPlugin("maven-publish") && !pluginManager.hasPlugin("java-platform")
            val coordinates = providers.provider {
                if (!published) {
                    ""
                } else {
                    extensions.getByType(PublishingExtension::class.java).publications
                        .withType(MavenPublication::class.java)
                        .map { "${it.groupId}:${it.artifactId}" }
                        .ifEmpty { listOf("${project.group}:${project.name}") }
                        .sorted()
                        .joinToString(",")
                }
            }
            configurations.consumable("publishedModuleElements") {
                description = "The Maven coordinates this project publishes, as an attribute for the bill of materials"
                attributes {
                    attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, "framework-published-module"))
                    attributeProvider(Attribute.of("framework.publishedModule", String::class.java), coordinates)
                }
            }
        }
        if (path in examples) {
            @Suppress("UNCHECKED_CAST")
            val covered = (extra.properties["featuresCovered"] as? Collection<String>)?.toList().orEmpty()
            configurations.consumable("featuresCoveredElements") {
                description = "The framework features this example exercises, as an attribute for the coverage gate"
                attributes {
                    attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, "framework-features-covered"))
                    attribute(Attribute.of("framework.featuresCovered", String::class.java), covered.joinToString(","))
                }
            }
            if (tasks.names.contains("verifyMigrationLock") && tasks.names.contains("qualityGate")) {
                tasks.named("qualityGate") { dependsOn("verifyMigrationLock") }
            }
        }
    }
}
