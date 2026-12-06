plugins {
    `java-platform`
    `maven-publish`
    signing
}

group = providers.gradleProperty("groupId").get()

description =
    "Ultima Nexus JVM Bill of Materials - Aligns the version of every published Ultima Nexus JVM module, so a " +
        "consumer declares this one platform and then each module without a version."

val publishedModuleAttribute = Attribute.of("framework.publishedModule", String::class.java)
val publishedModuleCandidates = configurations.create("publishedModuleCandidates") {
    description = "Every framework project, resolved to read the Maven coordinates it publishes"
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, "framework-published-module"))
    }
}
(extra["framework.publishedModuleCandidatePaths"] as String).split(",").filter(String::isNotEmpty).forEach {
    publishedModuleCandidates.dependencies.add(dependencyFactory.createProjectDependency(it))
}
val publishedCoordinates: Provider<List<String>> =
    publishedModuleCandidates.incoming.resolutionResult.rootComponent.map { root ->
        root.dependencies
            .flatMap { dependency ->
                check(dependency is ResolvedDependencyResult) { "Cannot read the coordinates published by $dependency" }
                dependency.resolvedVariant.attributes.getAttribute(publishedModuleAttribute).orEmpty().split(",")
            }
            .filter(String::isNotEmpty)
            .distinct()
            .sorted()
    }

val bomVersion = version.toString()
val constraintHandler = project.dependencies.constraints
configurations.named("api") {
    dependencyConstraints.addAllLater(
        publishedCoordinates.map { coordinates -> coordinates.map { constraintHandler.create("$it:$bomVersion") } },
    )
}

fun publishProperty(name: String): Provider<String> = providers.gradleProperty("publish.$name")

publishing {
    publications.register<MavenPublication>("maven") {
        from(components["javaPlatform"])
        pom {
            name = project.name
            description = provider { project.description }
            inceptionYear = publishProperty("inceptionYear")
            url = publishProperty("projectUrl")
            licenses {
                license {
                    name = publishProperty("licenseName").orElse("The Apache License, Version 2.0")
                    this.url = publishProperty("licenseUrl").orElse("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    distribution = "repo"
                }
            }
            developers {
                developer {
                    id = publishProperty("developerId")
                    name = publishProperty("developerName")
                    email = publishProperty("developerEmail")
                    this.url = publishProperty("developerUrl")
                    organization = publishProperty("developerOrganization")
                    organizationUrl = publishProperty("developerOrganizationUrl")
                }
            }
            scm {
                this.url = publishProperty("scmUrl")
                connection = publishProperty("scmConnection")
                developerConnection = publishProperty("scmDeveloperConnection")
            }
            issueManagement {
                system = "GitHub Issues"
                this.url = publishProperty("issuesUrl")
            }
        }
    }
}

configurations.consumable("bomPomElements") {
    description = "The generated POM of the bill of materials, as an input for the coverage guard"
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, "framework-bom-pom"))
    }
    outgoing.artifact(tasks.named<GenerateMavenPom>("generatePomFileForMavenPublication").map { it.destination })
}

val signingKey = providers.gradleProperty("signingKey").orElse(providers.environmentVariable("SIGNINGKEY"))
val signingPassword = providers.gradleProperty("signingPassword").orElse(providers.environmentVariable("SIGNINGPASSWORD"))

signing {
    val key = signingKey.orNull.orEmpty()
    if (key.isNotBlank()) {
        useInMemoryPgpKeys(key, signingPassword.orNull.orEmpty())
    }
    setRequired(false)
    sign(publishing.publications)
}

run {
    val hasKey = signingKey.map { it.isNotBlank() }.orElse(false)
    val message =
        "Publishing to a remote repository requires signing, but no signing key is configured: set the Gradle " +
            "property signingKey (or the environment variable SIGNINGKEY) and its password."
    tasks.withType<PublishToMavenRepository>().configureEach {
        doFirst { check(hasKey.get()) { message } }
    }
}
