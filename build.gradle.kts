buildscript {
    dependencies {
        classpath(libs.javax.activation.api)
    }
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.gradle.project.root)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.vaadin) apply false
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.htmx) apply false
    alias(libs.plugins.ultimanexus.jvm.bundle.application.with.jooq) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.spring) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
}

dependencyAnalysis {
    issues {
        project(":example-spring-application") {
            onUnusedDependencies {
                exclude(
                    "dev.daymor.ultimanexus.jvm:starter-spring-classic-backend",
                    "dev.daymor.ultimanexus.jvm:starter-spring-integration-test",
                    "dev.daymor.ultimanexus.jvm:starter-spring-functional-test",
                    "dev.daymor.ultimanexus.jvm:starter-spring-performance-test",
                )
            }
            onUnusedAnnotationProcessors {
                exclude(
                    "org.projectlombok:lombok",
                    "dev.daymor.ultimanexus.jvm:processor-java-spring-hibernate",
                )
            }
            onUsedTransitiveDependencies {
                severity("ignore")
            }
            onCompileOnly {
                exclude("org.springframework.boot:spring-boot-data-jpa-test")
            }
        }
        project(":spring-web-mvc-exception") {
            onUnusedDependencies {
                exclude("org.hamcrest:hamcrest")
            }
        }
        project(":processor-source-javac") {
            onCompileOnly {
                exclude("org.jspecify:jspecify")
            }
        }
        project(":processor-java-common") {
            onCompileOnly {
                exclude("org.jspecify:jspecify")
            }
        }
        project(":dsljson-serializer") {
            onUsedTransitiveDependencies {
                exclude("org.projectlombok:lombok")
            }
        }
        project(":processor-java-jpa") {
            onUnusedDependencies {
                exclude(":annotation-jvm")
            }
        }
        project(":processor-java-hibernate") {
            onUnusedDependencies {
                exclude(":annotation-jvm")
            }
        }
        project(":processor-java-spring-stack") {
            onUnusedDependencies {
                exclude(":annotation-jvm")
            }
        }
        project(":example-spring-annotation") {
            onUnusedDependencies {
                exclude("dev.daymor.ultimanexus.jvm:starter-spring-classic-backend")
            }
            onUnusedAnnotationProcessors {
                exclude("org.projectlombok:lombok")
            }
            onCompileOnly {
                exclude("dev.daymor.ultimanexus.jvm:annotation-jvm")
            }
            onUsedTransitiveDependencies {
                severity("ignore")
            }
        }
        project(":example-spring-customized") {
            onUnusedDependencies {
                exclude("dev.daymor.ultimanexus.jvm:starter-spring-classic-backend")
            }
            onUnusedAnnotationProcessors {
                exclude("org.projectlombok:lombok")
            }
            onCompileOnly {
                exclude("dev.daymor.ultimanexus.jvm:annotation-jvm")
            }
            onUsedTransitiveDependencies {
                severity("ignore")
            }
        }
        project(":example-spring-reactive") {
            onUnusedDependencies {
                exclude(
                    "dev.daymor.ultimanexus.jvm:starter-spring-reactive-backend",
                    "dev.daymor.ultimanexus.jvm:starter-spring-integration-test",
                    "dev.daymor.ultimanexus.jvm:starter-spring-functional-test",
                    "dev.daymor.ultimanexus.jvm:starter-spring-performance-test",
                    "dev.daymor.ultimanexus.jvm:starter-spring-test-base",
                    "dev.daymor.ultimanexus.jvm:starter-spring-reactive-test",
                    "org.springframework.boot:spring-boot-starter-test",
                    "org.springframework.boot:spring-boot-starter-webflux",
                    "org.springframework.cloud:spring-cloud-stream",
                )
            }
            onUnusedAnnotationProcessors {
                exclude(
                    "org.projectlombok:lombok",
                    "org.mapstruct:mapstruct-processor",
                    "dev.daymor.ultimanexus.jvm:processor-java-spring-application",
                )
            }
            onCompileOnly {
                exclude("org.mapstruct:mapstruct")
            }
            onUsedTransitiveDependencies {
                severity("ignore")
            }
        }
        project(":example-spring-action-reactive") {
            onUnusedDependencies {
                exclude("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test")
            }
        }
        project(":spring-exception-functional-test") {
            onRuntimeOnly {
                exclude("org.springframework:spring-web")
            }
        }
        project(":spring-web-mvc-exception-integration-test") {
            onUnusedDependencies {
                exclude("org.hamcrest:hamcrest")
            }
        }
    }
}

val frameworkFeatureCatalog =
    listOf(
        "GenerateStack", "GenerateApplication", "GenerateDto", "GenerateTests", "GenerateClient",
        "GenerateFrontend", "ListView", "DetailView", "Wizard", "UiAction", "UiField", "GeneratePage", "GenerateMigration", "RetiredColumn", "ReadGrant", "TransitionBy",
        "Queryable", "Patch", "Bulk", "Relationship",
        "Async", "Action", "StateMachine", "Transition", "Events", "ExposeMessaging", "ExposeCli",
        "Secured", "PreAuth", "OwnedBy", "OwnedThrough", "RestrictedField", "Masked", "TenantScoped", "Cached", "RateLimit", "Observed",
        "Logged", "CallHttp", "CallAi", "PersistJpa", "PersistJooq", "PersistJdbc", "PersistR2dbc",
        "Aggregatable", "Groupable", "Searchable",
        "PersistencePolicy", "StoreFile", "ImageRenditions", "AudioRenditions", "Derive", "BatchImport", "BatchExport", "ApiMeta",
        "Schedule", "Expires", "PurgeChildless", "Export", "SendNotification", "ExposeStream", "History", "FeatureFlag",
        "Resilience", "GenerateGateway", "Saga", "SagaStep", "PersonalData", "SubjectId", "WebhookSubscribable",
        "ExposeGraphQl", "ExposeGrpc", "CrudApi", "ReadOnlyApi", "BusinessKey", "GenerateEntity",
        "GenerateRepository", "GenerateOutputPort", "GenerateService", "GenerateInputAdapter",
        "GenerateController", "PersistOnly", "ValueObject",
        "ExposeRest", "ExposeReactiveRest", "ExposeReactiveMessaging", "CallHttpReactive", "SecuredCrudApi",
        "ApiInfo", "ApiSecurity", "ProblemType", "BatchLoad", "BatchDrain", "BatchJob",
        "DtoNaming", "DtoField", "Filter", "Id", "CompositeKey", "Persistence", "Schema", "Indexed", "Unique", "Check",
        "JsonColumn", "InSecondaryTable",
        "ChildrenEditor",
        "JobHandler", "ReactiveJobHandler",
        "EnrichmentSource", "EmbeddingSource",
        "LocalAccount",
    )

val featuresCoveredAttribute = Attribute.of("framework.featuresCovered", String::class.java)
val featuresCoveredCandidates = configurations.create("featuresCoveredCandidates") {
    description = "Every example project, resolved to read the features it declares"
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, "framework-features-covered"))
    }
}
(extra["framework.examplePaths"] as String).split(",").filter(String::isNotEmpty).forEach {
    featuresCoveredCandidates.dependencies.add(dependencyFactory.createProjectDependency(it))
}
val declaredCoverageByExample: Provider<Map<String, List<String>>> =
    featuresCoveredCandidates.incoming.resolutionResult.rootComponent.map { root ->
        root.dependencies.associate { dependency ->
            check(dependency is ResolvedDependencyResult) { "Cannot read the features covered by $dependency" }
            val project = (dependency.selected.id as ProjectComponentIdentifier).projectPath
            val covered = dependency.resolvedVariant.attributes.getAttribute(featuresCoveredAttribute).orEmpty()
            project to covered.split(",").filter(String::isNotEmpty)
        }
    }

val exampleSourceDirs = (extra["framework.exampleSourceDirs"] as String).split(",").filter(String::isNotEmpty)

tasks.register("verifyFeatureCoverage") {
    group = "verification"
    description = "Fails if any catalogued framework feature, or any required annotation pair, is exercised by no example."

    val catalog = frameworkFeatureCatalog
    val declared = declaredCoverageByExample
    inputs.property("declaredCoverage", declared)
    val pairsFile = layout.projectDirectory.file("gradle/annotation-pairs.txt").asFile
    val exampleSources = files(exampleSourceDirs)
        .asFileTree
        .matching { include("**/*.java") }
    inputs.file(pairsFile).withPropertyName("annotationPairs").withPathSensitivity(PathSensitivity.NONE)
    inputs.files(exampleSources).withPropertyName("exampleSources").withPathSensitivity(PathSensitivity.RELATIVE)

    doLast {
        class AnnotationPairResult(val failures: List<String>, val pending: List<String>, val required: Int, val notApplicable: Int)

        fun checkAnnotationPairs(): AnnotationPairResult {
            val constraints = linkedMapOf<String, Set<String>>()
            val surfaces = linkedMapOf<String, Set<String>>()
            val pairs = linkedMapOf<Pair<String, String>, Pair<String, String>>()
            val failures = mutableListOf<String>()
            pairsFile.readLines().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
                val kind = line.substringBefore(' ')
                val rest = line.substringAfter(' ')
                when (kind) {
                    "constraint", "surface" -> {
                        val names = rest.substringAfter('=').split(',').map(String::trim).filter(String::isNotEmpty).toSet()
                        (if (kind == "constraint") constraints else surfaces)[rest.substringBefore('=').trim()] = names
                    }
                    "pair" -> {
                        val parts = rest.split('|').map(String::trim)
                        val sides = parts[0].split(" x ").map(String::trim)
                        if (sides.size != 2 || parts.size < 2) {
                            failures.add("Malformed annotation-pair line: '$line'")
                        } else {
                            pairs[sides[0] to sides[1]] = parts[1] to parts.getOrElse(2) { "" }
                        }
                    }
                    else -> failures.add("Unknown annotation-pair directive: '$line'")
                }
            }
            val skipped = Regex("""\"(\\.|[^\"\\])*\"|/\*.*?\*/|//[^\n]*""", RegexOption.DOT_MATCHES_ALL)
            val annotation = Regex("@([A-Z]\\w+)")
            fun annotationsOf(file: File): Set<String> =
                annotation.findAll(file.readText().replace(skipped, "")).map { it.groupValues[1] }.toSet()
            val types = exampleSources.files.toList()
            val packageAnnotations = types.filter { it.name == "package-info.java" }.associate { it.parentFile to annotationsOf(it) }
            val declarations = types.filter { it.name != "package-info.java" }
                .associateWith { annotationsOf(it) + packageAnnotations[it.parentFile].orEmpty() }
            val pending = mutableListOf<String>()
            var required = 0
            var notApplicable = 0
            for ((constraint, constraintNames) in constraints) {
                for ((surface, surfaceNames) in surfaces) {
                    val key = constraint to surface
                    val (status, note) = pairs[key]
                        ?: run {
                            failures.add("Annotation pair '$constraint x $surface' is not declared in ${pairsFile.name}: add a line with a status and a note")
                            continue
                        }
                    val witness = declarations.entries.firstOrNull { (_, found) ->
                        found.any(constraintNames::contains) && found.any(surfaceNames::contains)
                    }
                    when (status) {
                        "required" -> if (witness == null) {
                            failures.add("Annotation pair '$constraint x $surface' is required but no example type declares ${constraintNames} together with ${surfaceNames}")
                        } else {
                            required++
                        }
                        "pending" -> if (witness != null) {
                            failures.add("Annotation pair '$constraint x $surface' is marked pending but ${witness.key.name} now declares both: mark it required")
                        } else {
                            pending.add("$constraint x $surface - $note")
                        }
                        "na" -> if (note.isBlank()) {
                            failures.add("Annotation pair '$constraint x $surface' is not applicable but gives no reason")
                        } else {
                            notApplicable++
                        }
                        else -> failures.add("Annotation pair '$constraint x $surface' has unknown status '$status' (required, pending or na)")
                    }
                }
            }
            pairs.keys.filter { it.first !in constraints || it.second !in surfaces }.forEach {
                failures.add("Annotation pair '${it.first} x ${it.second}' names an undeclared constraint or surface")
            }
            return AnnotationPairResult(failures, pending, required, notApplicable)
        }

        val declaredByExample = declared.get()
        val covered = declaredByExample.values.flatten().toSet()
        val uncovered = catalog.filterNot { covered.contains(it) }
        val undeclaredExamples = declaredByExample.filterValues { it.isEmpty() }.keys
        val unknown = covered.filterNot { catalog.contains(it) }

        val problems = mutableListOf<String>()
        if (uncovered.isNotEmpty()) {
            problems.add("Framework features covered by NO example: $uncovered")
        }
        if (unknown.isNotEmpty()) {
            problems.add("Examples declare features not in the catalog (typo or missing catalog entry): $unknown")
        }
        if (undeclaredExamples.isNotEmpty()) {
            logger.warn("Example projects with no featuresCovered declaration: $undeclaredExamples")
        }

        val pairResult = checkAnnotationPairs()
        problems.addAll(pairResult.failures)
        pairResult.pending.forEach { logger.warn("Annotation pair pending: $it") }

        if (problems.isNotEmpty()) {
            throw GradleException("Feature-coverage gate failed:\n  " + problems.joinToString("\n  "))
        }
        logger.lifecycle(
            "Feature-coverage gate: all ${catalog.size} catalogued features covered; " +
                "${pairResult.required} annotation pairs covered, ${pairResult.pending.size} pending, ${pairResult.notApplicable} not applicable.",
        )
    }
}

val bomPath = extra["framework.bomPath"] as String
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
val bomPomFiles = configurations.create("bomPom") {
    description = "The generated POM of the bill of materials"
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, "framework-bom-pom"))
    }
}
if (bomPath.isNotEmpty()) {
    bomPomFiles.dependencies.add(dependencyFactory.createProjectDependency(bomPath))
}

val verifyBomCoversPublishedModules = tasks.register("verifyBomCoversPublishedModules") {
    group = "verification"
    description = "Fails if a published module is missing from the bill of materials, or the bill lists one that is not published."

    val published = publishedCoordinates
    val bomPom: org.gradle.api.file.FileCollection = files(bomPomFiles)
    val bomProjectPath = bomPath
    val bomVersion = project.version.toString()
    inputs.property("publishedCoordinates", published)
    inputs.files(bomPom).withPropertyName("bomPom").withPathSensitivity(PathSensitivity.NONE)

    doLast {
        check(bomProjectPath.isNotEmpty()) { "No project ultima-nexus-jvm-bom exists: the bill of materials is missing" }
        val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        val document = factory.newDocumentBuilder().parse(bomPom.singleFile)
        val management = document.getElementsByTagNameNS("*", "dependencyManagement").item(0) as org.w3c.dom.Element?
        val entries = management?.getElementsByTagNameNS("*", "dependency")
        fun org.w3c.dom.Element.child(name: String) = getElementsByTagNameNS("*", name).item(0).textContent.trim()
        val managedVersions = sortedMapOf<String, String>()
        for (index in 0 until (entries?.length ?: 0)) {
            val dependency = entries!!.item(index) as org.w3c.dom.Element
            managedVersions["${dependency.child("groupId")}:${dependency.child("artifactId")}"] = dependency.child("version")
        }
        val managed = managedVersions.keys
        val expected = published.get().toSortedSet()
        val missing = expected - managed.toSet()
        val unexpected = managed.toSet() - expected
        val problems = mutableListOf<String>()
        if (missing.isNotEmpty()) {
            problems.add("Published modules missing from the bill of materials (${missing.size}): $missing")
        }
        if (unexpected.isNotEmpty()) {
            problems.add("The bill of materials manages modules that are not published (${unexpected.size}): $unexpected")
        }
        val wrongVersion = managedVersions.filterValues { it != bomVersion }
        if (wrongVersion.isNotEmpty()) {
            problems.add("The bill of materials manages modules at a version other than $bomVersion: $wrongVersion")
        }
        if (expected.isEmpty()) {
            problems.add("No published module was found: the publishing variants of the framework projects are missing")
        }
        if (problems.isNotEmpty()) {
            throw GradleException("Bill-of-materials guard failed:\n  " + problems.joinToString("\n  "))
        }
        logger.lifecycle("Bill-of-materials guard: the bill manages all ${expected.size} published modules.")
    }
}

tasks.matching { it.name == "qualityGate" }.configureEach { dependsOn(verifyBomCoversPublishedModules) }

val matrixAxes: Map<String, Map<String, List<String>>> =
    mapOf(
        "persistence" to mapOf(
            "jpa" to listOf("PersistJpa"),
            "jooq" to listOf("PersistJooq"),
            "jdbc" to listOf("PersistJdbc"),
            "r2dbc" to listOf("PersistR2dbc"),
        ),
        "transport" to mapOf(
            "rest" to listOf("GenerateStack"),
            "messaging" to listOf("ExposeMessaging"),
            "reactive" to listOf("PersistR2dbc"),
            "cli" to listOf("ExposeCli"),
            "graphql" to listOf("ExposeGraphQl"),
            "grpc" to listOf("ExposeGrpc"),
        ),
        "frontend" to mapOf(
            "service" to listOf("GenerateFrontend"),
            "client" to listOf("GenerateClient"),
        ),
        "eventing" to mapOf(
            "events" to listOf("Events"),
            "cached" to listOf("Cached"),
        ),
    )

val matrixSuiteTask = "functionalTest"

fun examplePathsForMarkers(markers: List<String>): Provider<List<String>> =
    declaredCoverageByExample.map { declared ->
        declared
            .filterValues { covered -> markers.any { covered.contains(it) } }
            .keys
            .sorted()
    }

val matrixTestAll = tasks.register("matrixTest") {
    group = "verification"
    description = "Runs the functional suites across every backend/transport configuration leg."
}

matrixAxes.forEach { (axisName, legs) ->
    val axisCapitalised = axisName.replaceFirstChar { it.uppercase() }

    val axisTask = tasks.register("matrixTest$axisCapitalised") {
        group = "verification"
        description = "Runs the functional suites across every $axisName configuration leg."
    }
    matrixTestAll.configure { dependsOn(axisTask) }

    legs.forEach { (legName, markers) ->
        val legCapitalised = legName.replaceFirstChar { it.uppercase() }

        val legTask = tasks.register("matrixTest$axisCapitalised$legCapitalised") {
            group = "verification"
            description = "Runs the functional suites for the $axisName=$legName configuration leg."
        }
        axisTask.configure { dependsOn(legTask) }

        val examplePaths = examplePathsForMarkers(markers)

        legTask.configure {
            dependsOn(examplePaths.map { paths -> paths.map { "$it:$matrixSuiteTask" } })
            inputs.property("examplePaths", examplePaths)
            doLast {
                if (examplePaths.get().isEmpty()) {
                    logger.warn(
                        "Matrix leg $axisName=$legName has no example exercising " +
                            "${markers.joinToString("/")} — add one so this configuration is proven."
                    )
                }
            }
        }
    }
}
