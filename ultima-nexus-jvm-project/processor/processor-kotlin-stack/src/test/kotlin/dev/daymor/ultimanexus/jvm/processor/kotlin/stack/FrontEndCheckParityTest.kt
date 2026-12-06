/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.daymor.ultimanexus.jvm.processor.kotlin.stack

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import dev.daymor.ultimanexus.jvm.processor.java.spring.application.ApplicationProcessor
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.EntityCheck
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.EntityChecks
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackFrontEnd
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackProcessor
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.io.OutputStream
import java.io.StringWriter
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.stream.Stream
import javax.annotation.processing.Processor
import javax.tools.Diagnostic
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.SimpleJavaFileObject
import javax.tools.ToolProvider

/**
 * Compiles one refusal case per registered [EntityCheck] through every front end that turns an entity declaration
 * into code, and proves each front end reports it exactly when the check pipeline says the front end runs it.
 *
 * A front end that stopped running the pipeline, or a check, fails here for every case it skips; a new check with
 * no case fails [shouldCoverEveryRegisteredCheckWhenTheTableIsRead]. The excluded combinations are asserted too, so an
 * exclusion is a tested decision rather than a silent gap.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@OptIn(ExperimentalCompilerApi::class)
class FrontEndCheckParityTest {

    @Test
    fun shouldCoverEveryRegisteredCheckWhenTheTableIsRead() {
        assertThat(CASES.map(RefusalCase::check)).containsExactlyInAnyOrder(*EntityCheck.entries.toTypedArray())
    }

    @ParameterizedTest(name = "{0} through {1}")
    @MethodSource("combinations")
    fun shouldReportTheRefusalWhenTheFrontEndRunsTheCheck(
        check: EntityCheck,
        frontEnd: ProbeFrontEnd,
        @TempDir directory: Path,
    ) {
        val case = CASES.single { it.check == check }
        val runs = EntityChecks.runBy(frontEnd.pipeline).contains(check)

        val reported = frontEnd.compile(case, directory)

        if (runs) {
            assertThat(reported).describedAs("%s through %s", check, frontEnd)
                .anySatisfy { message -> assertThat(message).contains(case.message) }
        } else {
            assertThat(reported).describedAs("%s through %s", check, frontEnd)
                .noneSatisfy { message -> assertThat(message).contains(case.message) }
        }
    }

    /** A front end as the test drives it: the language, the trigger, and the pipeline front end it maps to. */
    enum class ProbeFrontEnd(val pipeline: StackFrontEnd) {

        JAVA_STACK(StackFrontEnd.JAVA_STACK) {
            override fun compile(case: RefusalCase, directory: Path) =
                javac(directory, listOf(StackProcessor()), listOf(), javaStandalone(case.java, "@GenerateStack"))
        },

        JAVA_STACK_SCHEMA_PASS(StackFrontEnd.STACK_SCHEMA_PASS) {
            override fun compile(case: RefusalCase, directory: Path) = javac(
                directory, listOf(StackProcessor()), listOf("-Aultimanexus.persist.phase=migrations"),
                javaStandalone(case.java, "@GenerateStack"),
            )
        },

        JAVA_FRONTEND_ONLY(StackFrontEnd.FRONTEND_ONLY) {
            override fun compile(case: RefusalCase, directory: Path) =
                javac(directory, listOf(StackProcessor()), listOf(), javaStandalone(case.java, CLIENT_TRIGGER))
        },

        JAVA_ENTITY_SCHEMA(StackFrontEnd.ENTITY_SCHEMA) {
            override fun compile(case: RefusalCase, directory: Path) =
                javac(directory, listOf(StackProcessor()), listOf(), javaStandalone(case.java, "@GenerateEntity"))
        },

        JAVA_APPLICATION(StackFrontEnd.APPLICATION) {
            override fun compile(case: RefusalCase, directory: Path) =
                javac(directory, listOf(ApplicationProcessor()), listOf(), javaApplication(case.java))
        },

        KOTLIN_STACK(StackFrontEnd.KOTLIN_STACK) {
            override fun compile(case: RefusalCase, directory: Path) =
                ksp(KotlinStackProcessorProvider(), kotlinStandalone(case.kotlin))
        },

        KOTLIN_APPLICATION(StackFrontEnd.APPLICATION) {
            override fun compile(case: RefusalCase, directory: Path) =
                ksp(KotlinApplicationProcessorProvider(), kotlinApplication(case.kotlin))
        },
        ;

        /** Whether the trigger of this front end is the stack annotation itself, which a case may configure. */
        open val triggeredByTheStack: Boolean
            get() = this != JAVA_FRONTEND_ONLY && this != JAVA_ENTITY_SCHEMA

        /**
         * Compiles the case and returns every error and note reported against the probe declaration.
         *
         * @param  case      the refusal case.
         * @param  directory a scratch directory for the compiler's output.
         * @return           the reported messages.
         */
        abstract fun compile(case: RefusalCase, directory: Path): List<String>
    }

    /**
     * One declaration shape, in one language: what the probe entity carries beyond its identifier and `code`.
     *
     * @property typeAnnotations the annotations on the entity.
     * @property stackAttributes the attributes of the entity's `@GenerateStack`, empty for none.
     * @property codeAnnotation  the annotation on the `code` property.
     * @property extraProperty   one more property, empty for none.
     */
    data class Declaration(
        val typeAnnotations: String,
        val stackAttributes: String = "",
        val codeAnnotation: String = "",
        val extraProperty: String = "",
    )

    /**
     * A declaration one [EntityCheck] refuses or notes, written in both languages.
     *
     * @property check    the check that reports it.
     * @property message  a fragment of what the check reports.
     * @property java     the declaration in Java.
     * @property kotlin   the declaration in Kotlin.
     */
    data class RefusalCase(val check: EntityCheck, val message: String, val java: Declaration, val kotlin: Declaration)

    private companion object {

        /** The trigger of an entity generating only its client. */
        const val CLIENT_TRIGGER = "@GenerateClient(service = \"shop\")"

        /** The package every probe is declared in. */
        const val PACKAGE = "probe"

        /** The reactive store and transport, which honours no field restriction. */
        const val REACTIVE = "@PersistR2dbc @ExposeReactiveRest"

        /** A JPA store under a reactive controller: the adapter is blocking, so a business key has no lookup. */
        const val JPA_REACTIVE = "@PersistJpa @ExposeReactiveRest"

        /** One declaration per registered check. */
        val CASES = listOf(
            RefusalCase(
                EntityCheck.QUERYABLE_PAGINATION, "unknown pagination mode",
                Declaration("@Queryable(pagination = \"PAGED\")"),
                Declaration("@Queryable(pagination = \"PAGED\")"),
            ),
            RefusalCase(
                EntityCheck.PERSISTENCE_CONFIG, "@Persistence(restorable = true) requires",
                Declaration("@Persistence(restorable = true)"),
                Declaration("@Persistence(restorable = true)"),
            ),
            RefusalCase(
                EntityCheck.IMMUTABLE_WRITES, "requested on an entity annotated @Persistence(immutable = true)",
                Declaration(
                    "@Persistence(immutable = true)",
                    stackAttributes = "operations = {CrudOperation.SAVE, CrudOperation.FIND_ALL}",
                ),
                Declaration(
                    "@Persistence(immutable = true)",
                    stackAttributes = "operations = [CrudOperation.SAVE, CrudOperation.FIND_ALL]",
                ),
            ),
            RefusalCase(
                EntityCheck.RELATIONSHIP_DECLARATIONS, "patchable=true is a no-op on to-one relationships",
                Declaration("", extraProperty = "@Relationship(patchable = true) Campaign campaign"),
                Declaration("", extraProperty = "@field:Relationship(patchable = true) val campaign: Campaign?"),
            ),
            RefusalCase(
                EntityCheck.DTO_MAPPER_CONFLICT, "'mapper' attribute is set together with",
                Declaration("@GenerateDto(mapper = String.class, dtoMapper = String.class)"),
                Declaration("@GenerateDto(mapper = String::class, dtoMapper = String::class)"),
            ),
            RefusalCase(
                EntityCheck.CACHE_PRINCIPAL_LEAK, "@Cached cannot be combined with @PreAuth SpEL",
                Declaration(
                    "@Cached @Secured(readRoles = \"USER\", preAuthorize = @PreAuth(findById = \"principal != null\"))",
                ),
                Declaration(
                    "@Cached @Secured(readRoles = [\"USER\"], " +
                        "preAuthorize = PreAuth(findById = \"principal != null\"))",
                ),
            ),
            RefusalCase(
                EntityCheck.PATCH_ORDER_COLUMN, "lacks @OrderColumn",
                Declaration("", extraProperty = "@ElementCollection List<String> tags"),
                Declaration("", extraProperty = "@field:ElementCollection val tags: List<String>"),
            ),
            RefusalCase(
                EntityCheck.HONOURED_CAPABILITIES,
                "@Secured(fieldAccess = true) cannot be applied to a reactive entity",
                Declaration("$REACTIVE @Secured(readRoles = \"USER\", fieldAccess = true)"),
                Declaration("$REACTIVE @Secured(readRoles = [\"USER\"], fieldAccess = true)"),
            ),
            RefusalCase(
                EntityCheck.DECLARED_OWNERSHIP, "names no property",
                Declaration("@OwnedBy(\"\")"),
                Declaration("@OwnedBy(\"\")"),
            ),
            RefusalCase(
                EntityCheck.BUSINESS_KEY_LOOKUP, "served by a reactive controller cannot be looked up",
                Declaration(JPA_REACTIVE, codeAnnotation = "@BusinessKey"),
                Declaration(JPA_REACTIVE, codeAnnotation = "@field:BusinessKey"),
            ),
            RefusalCase(
                EntityCheck.PERSIST_ONLY, "reachable from nowhere",
                Declaration("@PersistOnly @ExposeRest"),
                Declaration("@PersistOnly @ExposeRest"),
            ),
            RefusalCase(
                EntityCheck.STACK_PRECONDITIONS, "cannot apply @Secured(fieldAccess = true)",
                Declaration("@ExposeStream @Secured(readRoles = \"USER\", fieldAccess = true)"),
                Declaration("@ExposeStream @Secured(readRoles = [\"USER\"], fieldAccess = true)"),
            ),
        )

        /** The framework annotations a probe may use, imported by every probe. */
        val ANNOTATIONS = listOf(
            "BusinessKey", "Cached", "CrudOperation", "ExposeReactiveRest", "ExposeRest", "ExposeStream",
            "GenerateApplication", "GenerateClient", "GenerateDto", "GenerateEntity", "GenerateStack", "OwnedBy",
            "Persistence", "PersistJpa", "PersistOnly", "PersistR2dbc", "PreAuth", "Queryable", "Relationship",
            "Secured",
        )

        /** The mapping annotation a list property is stored through; the JPA API is not on the test path. */
        const val ELEMENT_COLLECTION = """
            package jakarta.persistence;

            public @interface ElementCollection {}
        """

        @JvmStatic
        fun combinations(): Stream<Arguments> =
            CASES.flatMap { case ->
                ProbeFrontEnd.entries
                    .filter { frontEnd -> frontEnd.triggeredByTheStack || case.java.stackAttributes.isEmpty() }
                    .map { frontEnd -> Arguments.of(case.check, frontEnd) }
            }.stream()

        fun imports(terminator: String): String =
            (ANNOTATIONS.map { "dev.daymor.ultimanexus.jvm.annotation.$it" } +
                listOf("jakarta.persistence.ElementCollection", "java.util.List", "java.util.UUID"))
                .joinToString("\n") { "import $it$terminator" }

        fun stackAnnotation(declaration: Declaration, trigger: String): String =
            if (trigger == "@GenerateStack" && declaration.stackAttributes.isNotEmpty()) {
                "@GenerateStack(${declaration.stackAttributes})"
            } else {
                trigger
            }

        fun javaComponents(declaration: Declaration): String =
            listOf("UUID id", "${declaration.codeAnnotation} String code".trim(), declaration.extraProperty)
                .filter(String::isNotEmpty).joinToString(", ")

        fun kotlinProperties(declaration: Declaration): String =
            listOf("val id: UUID?", "${declaration.codeAnnotation} val code: String".trim(), declaration.extraProperty)
                .filter(String::isNotEmpty).joinToString(", ")

        fun javaStandalone(declaration: Declaration, trigger: String): List<Pair<String, String>> = listOf(
            "Voucher.java" to """
                package $PACKAGE;
                ${imports(";")}
                ${stackAnnotation(declaration, trigger)}
                ${declaration.typeAnnotations}
                public record Voucher(${javaComponents(declaration)}) {}
            """.trimIndent(),
            "Campaign.java" to """
                package $PACKAGE;
                ${imports(";")}
                @GenerateStack
                public record Campaign(UUID id, String name) {}
            """.trimIndent(),
        )

        fun javaApplication(declaration: Declaration): List<Pair<String, String>> {
            val innerStack =
                if (declaration.stackAttributes.isEmpty()) "" else "@GenerateStack(${declaration.stackAttributes})"
            return listOf(
                "Shop.java" to """
                    package $PACKAGE;
                    ${imports(";")}
                    @GenerateApplication
                    public interface Shop {
                        ${declaration.typeAnnotations} $innerStack
                        record Voucher(${javaComponents(declaration)}) {}
                        record Campaign(UUID id, String name) {}
                    }
                """.trimIndent(),
            )
        }

        fun kotlinStandalone(declaration: Declaration): String = """
            package $PACKAGE
            ${imports("")}
            ${stackAnnotation(declaration, "@GenerateStack")}
            ${declaration.typeAnnotations}
            data class Voucher(${kotlinProperties(declaration)})

            @GenerateStack
            data class Campaign(val id: UUID?, val name: String)
        """.trimIndent()

        fun kotlinApplication(declaration: Declaration): String {
            val innerStack =
                if (declaration.stackAttributes.isEmpty()) "" else "@GenerateStack(${declaration.stackAttributes})"
            return """
                package $PACKAGE
                ${imports("")}
                @GenerateApplication
                class Shop {
                    ${declaration.typeAnnotations} $innerStack
                    data class Voucher(${kotlinProperties(declaration)})

                    data class Campaign(val id: UUID?, val name: String)
                }
            """.trimIndent()
        }

        // The generated sources refer to framework runtime types this test does not put on the classpath; only what
        // the processor reports against the probe declarations is the verdict.
        fun javac(
            directory: Path,
            processors: List<Processor>,
            options: List<String>,
            sources: List<Pair<String, String>>,
        ): List<String> {
            val files = (sources + ("ElementCollection.java" to ELEMENT_COLLECTION.trimIndent())).map { (name, code) ->
                object : SimpleJavaFileObject(URI.create("string:///$PACKAGE/$name"), JavaFileObject.Kind.SOURCE) {
                    override fun getCharContent(ignoreEncodingErrors: Boolean): CharSequence = code
                }
            }
            val probes = files.map { it.toUri() }
                .filter { it.path.endsWith("Voucher.java") || it.path.endsWith("Shop.java") }
                .toSet()
            val diagnostics = DiagnosticCollector<JavaFileObject>()
            val task = ToolProvider.getSystemJavaCompiler().getTask(
                StringWriter(), null, diagnostics,
                listOf(
                    "-proc:only",
                    "-s", Files.createDirectories(directory.resolve("generated")).toString(),
                    "-d", Files.createDirectories(directory.resolve("classes")).toString(),
                    "-classpath", System.getProperty("java.class.path"),
                ) + options,
                null, files,
            )
            task.setProcessors(processors)
            task.call()
            return diagnostics.diagnostics
                .filter { it.kind == Diagnostic.Kind.ERROR || it.kind == Diagnostic.Kind.NOTE }
                .filter { it.source != null && it.source.toUri() in probes }
                .map { it.getMessage(null) }
        }

        fun ksp(provider: SymbolProcessorProvider, source: String): List<String> {
            val compilation = KotlinCompilation().apply {
                sources = listOf(
                    SourceFile.kotlin("Probe.kt", source),
                    SourceFile.java("ElementCollection.java", ELEMENT_COLLECTION.trimIndent()),
                )
                inheritClassPath = true
                verbose = true
                messageOutputStream = OutputStream.nullOutputStream()
                configureKsp {
                    symbolProcessorProviders += provider
                }
            }
            return compilation.compile().messages.lines()
        }
    }
}
