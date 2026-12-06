plugins { alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application) }

description =
    "Ultima Nexus JVM Gateway Example - Focused annotation-driven API gateway routing each declared path prefix " +
        "to a logical backend service resolved through the registry."

extra["featuresCovered"] = listOf("GenerateGateway")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-gateway:${project.version}")
    annotationProcessor("dev.daymor.ultimanexus.jvm:processor-java-spring-application:${project.version}")

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.spring.boot.starter.test)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.boot:spring-boot-starter-test")
        }
        onUnusedAnnotationProcessors {
            exclude(
                "dev.daymor.ultimanexus.jvm:processor-java-hibernate",
                "org.mapstruct:mapstruct-processor",
                "org.projectlombok:lombok",
            )
        }
    }
}
