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
import com.tschuchort.compiletesting.kspSourcesDir
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.junit.jupiter.api.Test
import java.io.File
import java.io.OutputStream

/**
 * Verifies the Kotlin symbol processor against a real Kotlin compiler.
 *
 * The processor's contract is that a Kotlin declaration generates the same
 * stack a Java record does, and only a real compilation can judge that: a
 * hand-built symbol would assert the test's idea of Kotlin rather than the
 * compiler's.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@OptIn(ExperimentalCompilerApi::class)
class KotlinStackProcessorTest {

    /** A minimal annotated Kotlin entity. */
    private val voucher = """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import java.util.UUID

        @GenerateStack
        data class Voucher(val id: UUID?, val code: String, val percent: Double)
    """.trimIndent()

    @Test
    fun shouldGenerateTheCrudStackWhenTypeIsAnnotated() {
        val generated = generatedNamesOf(voucher)

        assertThat(generated).contains(
            "VoucherEntity.java",
            "VoucherRepository.java",
            "VoucherService.java",
            "VoucherController.java",
        )
    }

    @Test
    fun shouldMapKotlinBuiltInsToTheirJvmTypesWhenGeneratingTheEntity() {
        val entity = generatedFileOf(voucher, "VoucherEntity.java")

        // A Kotlin built-in is a compiler fiction over a JVM type: reporting `kotlin.String` would
        // make a plain scalar look like a user-declared type and mark the column @Embedded.
        assertThat(entity).contains("private String code;").contains("private double percent;")
        assertThat(entity).doesNotContain("kotlin.String").doesNotContain("@Embedded")
    }

    @Test
    fun shouldNameTheTableAfterTheDeclarationWhenNoneIsConfigured() {
        val entity = generatedFileOf(voucher, "VoucherEntity.java")

        assertThat(entity).contains("@Entity").contains("name = \"voucher\"")
    }

    @Test
    fun shouldGenerateNothingWhenNoTypeIsAnnotated() {
        val generated = generatedNamesOf(
            """
            package com.example

            data class Plain(val name: String)
            """.trimIndent(),
        )

        assertThat(generated).isEmpty()
    }

    @Test
    fun shouldReportAnErrorWhenTheIdTypeCannotBeResolved() {
        val result = compile(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack

            @GenerateStack
            data class NoIdentifier(val code: String)
            """.trimIndent(),
        )

        assertThat(result.messages).contains("cannot resolve ID type for NoIdentifier")
    }

    private fun generatedNamesOf(source: String): List<String> =
        generatedFiles(source).map(File::getName)

    private fun generatedFileOf(source: String, fileName: String): String {
        val file = generatedFiles(source).firstOrNull { it.name == fileName }
        assertThat(file).describedAs("generated %s", fileName).isNotNull()
        return file!!.readText()
    }

    private fun generatedFiles(source: String): List<File> {
        val compilation = newCompilation(source)
        // The generated Java is asserted as SOURCE. Compiling it here would additionally require
        // every framework runtime module the stack imports on the test classpath, which would make
        // this a test of the classpath rather than of the processor; the example project compiles
        // the generated stack for real.
        compilation.compile()
        return compilation.kspSourcesDir.walkTopDown().filter { it.isFile && it.extension == "java" }.toList()
    }

    private fun generatedResourcesOf(source: String): List<File> {
        val compilation = newCompilation(source)
        compilation.compile()
        return compilation.workingDir.walkTopDown()
            .filter { it.isFile && (it.extension == "proto" || it.extension == "graphqls") }
            .toList()
    }

    private fun compile(source: String) = newCompilation(source).compile()

    private fun newCompilation(source: String, options: Map<String, String> = mapOf()) = KotlinCompilation().apply {
        sources = listOf(SourceFile.kotlin("Subject.kt", source))
        inheritClassPath = true
        messageOutputStream = OutputStream.nullOutputStream()
        configureKsp {
            symbolProcessorProviders += KotlinStackProcessorProvider()
            processorOptions.putAll(options)
        }
    }

    @Test
    fun shouldGenerateTestSuitesWhenTheTypeRequestsThem() {
        val generated = generatedNamesOf(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import dev.daymor.ultimanexus.jvm.annotation.GenerateTests
            import java.util.UUID

            @GenerateStack
            @GenerateTests
            data class Badge(val id: UUID?, val label: String)
            """.trimIndent(),
        )

        assertThat(generated).contains("BadgeTestDataBuilder.java")
    }

    @Test
    fun shouldPluraliseTheRestPathWhenMappingTheController() {
        val controller = generatedFileOf(voucher, "VoucherController.java")

        // The path must come from the same helper the Java front end uses: it pluralises, and a
        // singular mapping would 404 every request the generated functional suite makes.
        assertThat(controller).contains("@RequestMapping(\"/vouchers\")")
    }

    @Test
    fun shouldCarryTheIdOnTheUpdateBodyWhenTheRequestTypeIsTheEntity() {
        val functionalTest = generatedFileOf(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.GenerateDto
            import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode
            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import dev.daymor.ultimanexus.jvm.annotation.GenerateTests
            import java.util.UUID

            @GenerateDto(mode = GenerateDtoMode.NONE)
            @GenerateStack
            @GenerateTests
            data class Coupon(val id: UUID?, val code: String)
            """.trimIndent(),
            "CouponFT.java",
        )

        // In NONE mode the request type IS the entity, so the update body carries the id. Reaching
        // that branch needs the `request` default recognised, and it is spelled `void` by javac but
        // `Unit` by Kotlin — miss that and the body drops the id and the update returns 400.
        assertThat(functionalTest).contains("\\\"id\\\":")
    }

    @Test
    fun shouldGenerateTheHistorySurfaceWhenTheTypeIsHistorized() {
        val generated = generatedNamesOf(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import dev.daymor.ultimanexus.jvm.annotation.History
            import java.util.UUID

            @GenerateStack
            @History
            data class Ledger(val id: UUID?, val label: String)
            """.trimIndent(),
        )

        assertThat(generated).contains("LedgerHistoryController.java")
    }

    @Test
    fun shouldExposeTheExportEndpointWhenTheTypeIsExportable() {
        val controller = generatedFileOf(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.Export
            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import dev.daymor.ultimanexus.jvm.annotation.Queryable
            import java.util.UUID

            @GenerateStack
            @Queryable(filterable = true)
            @Export
            data class Receipt(val id: UUID?, val label: String)
            """.trimIndent(),
            "ReceiptController.java",
        )

        // @Export contributes no file of its own: it widens the controller, so only the emitted
        // member proves the configuration reached the generators rather than defaulting off.
        assertThat(controller).contains("MvcControllerExport")
    }

    @Test
    fun shouldGenerateTheFilterSurfaceWhenTheTypeIsQueryable() {
        val generated = generatedNamesOf(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import dev.daymor.ultimanexus.jvm.annotation.Queryable
            import java.util.UUID

            @GenerateStack
            @Queryable(filterable = true, count = true)
            data class Coupon(val id: UUID?, val code: String)
            """.trimIndent(),
        )

        // The query block is resolved from the Kotlin declaration and passed to the same generators
        // the Java path drives, so a queryable Kotlin type gets the whole filter surface — including
        // the request record, which is rendered as source text through the neutral raw-source sink.
        assertThat(generated).contains(
            "CouponSpecifications.java",
            "CouponFetchPaths.java",
            "CouponPaths.java",
            "CouponInverseRegistry.java",
            "CouponFilterRequest.java",
        )
    }

    @Test
    fun shouldGenerateTheDtoArtefactsWhenTheTypeSplitsItsRequestAndResponse() {
        val generated = generatedNamesOf(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.GenerateDto
            import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode
            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import java.util.UUID

            @GenerateStack
            @GenerateDto(mode = GenerateDtoMode.SPLIT)
            data class Invoice(val id: UUID?, val reference: String)
            """.trimIndent(),
        )

        assertThat(generated).contains(
            "InvoiceRequest.java",
            "InvoiceResponse.java",
            "InvoicePatchRequest.java",
            "InvoiceDtoMapper.java",
            "InvoiceEntityMapper.java",
        )
    }

    @Test
    fun shouldGenerateTheSecurityContributionWhenTheTypeIsSecured() {
        val generated = generatedNamesOf(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import dev.daymor.ultimanexus.jvm.annotation.Secured
            import java.util.UUID

            @GenerateStack
            @Secured(readRoles = ["USER"], writeRoles = ["ADMIN"])
            data class Ledger(val id: UUID?, val reference: String)
            """.trimIndent(),
        )

        assertThat(generated).contains("LedgerEntitySecurityContribution.java")
    }

    @Test
    fun shouldWriteTheTransportContractsWhenTheTypeExposesThem() {
        val resources = generatedResourcesOf(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl
            import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc
            import dev.daymor.ultimanexus.jvm.annotation.GenerateDto
            import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode
            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import java.util.UUID

            @GenerateStack
            @GenerateDto(mode = GenerateDtoMode.NONE)
            @ExposeGrpc
            @ExposeGraphQl
            data class Parcel(val id: UUID?, val reference: String)
            """.trimIndent(),
        ).map(File::getName)

        // A .proto and a .graphqls are build-time inputs to another tool rather than Java types, so
        // they travel through the neutral resource sink rather than the source one.
        assertThat(resources).contains("Parcel.proto", "Parcel.graphqls", "_roots.graphqls")
    }

    @Test
    fun shouldGenerateTheImageRenditionsWhenAnAttachmentDeclaresThem() {
        val renditions = generatedFileOf(photoMember("sizes = [144, 512]"), "MemberThumbnailImageRenditions.java")

        assertThat(renditions).contains("VARIANT_144 = \"144.webp\"").contains("implements FileDerivation")
    }

    @Test
    fun shouldReportAnErrorWhenImageRenditionsRepeatASize() {
        val result = compile(photoMember("sizes = [144, 144]"))

        assertThat(result.messages).contains("listing sizes more than once")
    }

    @Test
    fun shouldAcceptAnOwnedTypeWhoseServiceCacheIsOn() {
        val result = compile(ownedMemo("@Cached"))

        assertThat(result.messages).doesNotContain("cannot be combined with @OwnedBy")
    }

    @Test
    fun shouldReportAnErrorWhenASharedHttpCacheWouldServeOneOwnersRowToAnother() {
        val result = compile(ownedMemo("@Cached(httpCacheControl = HttpCachePolicy.PUBLIC)"))

        assertThat(result.messages).contains("httpCacheControl = PUBLIC")
    }

    @Test
    fun shouldConfineTheEntityByTenantWhenTheTypeIsTenantScopedOnJpa() {
        val entity = generatedFileOf(tenantInvoice(""), "InvoiceEntity.java")

        assertThat(entity).contains("@TenantId")
    }

    @Test
    fun shouldConfineTheJdbcAdapterByTenantWhenTheTypeIsTenantScoped() {
        val files = generatedFiles(tenantInvoice("@PersistJdbc"))
        val adapter = files.first { it.name == "InvoicePersistenceAdapter.java" }.readText()
        val entity = files.first { it.name == "InvoiceEntity.java" }.readText()

        // The Kotlin front end reads @TenantScoped into the same metadata the Java one does, so the generated
        // adapter states the tenant in every statement and the entity maps the column it is stated against.
        assertThat(adapter)
            .contains("this.tenancy = JdbcTenancy.of(tenantContext);")
            .contains("this.template = this.tenancy.confine(aggregateTemplate);")
        assertThat(entity).contains("@JdbcTenantColumn")
    }

    @Test
    fun shouldConfineTheJooqAdapterByTenantWhenTheTypeIsTenantScoped() {
        val adapter = generatedFileOf(tenantInvoice("@PersistJooq"), "InvoicePersistenceAdapter.java")

        assertThat(adapter)
            .contains("this.tenancy = JooqTenancy.of(tenantContext);")
            .contains(".confinedTo(this.tenancy, Tables.INVOICE.TENANT_ID)")
    }

    @Test
    fun shouldConfineTheR2dbcAdapterByTenantWhenTheTypeIsTenantScoped() {
        val files = generatedFiles(tenantInvoice("@PersistR2dbc @ExposeReactiveRest"))
        val adapter = files.first { it.name == "InvoicePersistenceAdapter.java" }.readText()
        val entity = files.first { it.name == "InvoiceEntity.java" }.readText()

        // The Kotlin front end reads @TenantScoped into the same metadata the Java one does, so the reactive
        // adapter states the tenant of the subscribing pipeline in every statement.
        assertThat(adapter)
            .contains("this.template = R2dbcTenancy.rowLevel(tenantContext).confine(entityTemplate);")
        assertThat(entity).contains("@R2dbcTenantColumn")
    }

    @Test
    fun shouldRouteTheJdbcAdapterToTheTenantSchemaWhenTheSchemaStrategyIsDeclared() {
        val adapter = generatedFileOf(
            tenantInvoice("@PersistJdbc", "@TenantScoped(strategy = \"SCHEMA\")"),
            "InvoicePersistenceAdapter.java",
        )

        assertThat(adapter)
            .contains("this.tenancy = JdbcTenancy.schema(tenantContext);")
            .contains("this.template = this.tenancy.confine(aggregateTemplate);")
    }

    @Test
    fun shouldReportAnErrorWhenAReactiveTypeRestrictsFields() {
        val result = compile(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest
            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc
            import dev.daymor.ultimanexus.jvm.annotation.Secured
            import java.util.UUID

            @GenerateStack
            @ExposeReactiveRest
            @PersistR2dbc
            @Secured(readRoles = ["USER"], fieldAccess = true)
            data class Badge(val id: UUID?, val code: String)
            """.trimIndent(),
        )

        assertThat(result.messages).contains("@Secured(fieldAccess = true) cannot be applied to a reactive entity")
    }

    @Test
    fun shouldReportAnErrorWhenATypeIsOwnedThroughNoParent() {
        val result = compile(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
            import dev.daymor.ultimanexus.jvm.annotation.OwnedThrough
            import java.util.UUID

            @GenerateStack
            @OwnedThrough("parent")
            data class Note(val id: UUID?, val text: String)
            """.trimIndent(),
        )

        assertThat(result.messages).contains("@OwnedThrough(\"parent\") on Note")
    }

    @Test
    fun shouldGenerateNoWriteWhenTheTypeIsMappedReadOnly() {
        val controller = generatedFileOf(readOnlyRate, "RateController.java")

        // The persistence configuration is read from a Kotlin declaration as from a Java one, and a read-only
        // mapping drops every write: a POST would reach an entity Hibernate refuses to insert through.
        assertThat(controller).contains("MvcControllerFindAll").doesNotContain("MvcControllerSave")
    }

    @Test
    fun shouldPersistThroughTheDefaultStoreWhenTheBuildNamesOne() {
        val compilation = newCompilation(voucher, mapOf("ultimanexus.persist.default" to "JDBC"))
        compilation.compile()
        val entity = compilation.kspSourcesDir.walkTopDown().first { it.name == "VoucherEntity.java" }.readText()

        assertThat(entity).doesNotContain("jakarta.persistence.Entity").contains("org.springframework.data")
    }

    @Test
    fun shouldOfferNoCollectionReadWhenNoOwningSideServesIt() {
        val client = generatedFileOf(unservedCampaign, "CampaignClient.java")

        // The declared read is noted as generating nothing, and the typed client offers no call answering 404.
        assertThat(compile(unservedCampaign).messages).contains("FIND generates no endpoint")
        assertThat(client).contains("class CampaignClient").doesNotContain("findVouchers")
    }

    @Test
    fun shouldGateAndLimitTheControllerWhenTheTypeDeclaresIt() {
        val controller = generatedFileOf(gatedVoucher, "GatedVoucherController.java")

        assertThat(controller).contains("@RateLimited").contains("@FeatureGated(\"vouchers\")")
    }

    @Test
    fun shouldReportAnErrorWhenTheFeatureFlagIsNotDeclared() {
        val compilation = newCompilation(gatedVoucher, mapOf("ultimanexus.featureflags.declared" to "billing"))

        assertThat(compilation.compile().messages).contains("@FeatureFlag(\"vouchers\") names a flag this application")
    }

    @Test
    fun shouldReportAnErrorWhenTheApiVersionIsBelowOne() {
        val result = compile(apiDeclared("@ApiMeta(version = 0)"))

        assertThat(result.messages).contains("@ApiMeta: version must be >= 1")
    }

    @Test
    fun shouldReportAnErrorWhenThePatchStrategyIsNotAllowed() {
        val result =
            compile(apiDeclared("@Patch(value = PatchStrategy.JSON_PATCH, allowed = [PatchStrategy.MERGE_DTO])"))

        assertThat(result.messages).contains("@Patch.value (JSON_PATCH) must appear in @Patch.allowed")
    }

    private fun tenantInvoice(store: String, scope: String = "@TenantScoped"): String =
        """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest
        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc
        import dev.daymor.ultimanexus.jvm.annotation.PersistJooq
        import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc
        import dev.daymor.ultimanexus.jvm.annotation.TenantScoped
        import java.util.UUID

        @GenerateStack
        $scope
        $store
        data class Invoice(val id: UUID?, val label: String)
        """.trimIndent()

    private fun ownedMemo(cached: String): String =
        """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.CacheTier
        import dev.daymor.ultimanexus.jvm.annotation.Cached
        import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy
        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import dev.daymor.ultimanexus.jvm.annotation.OwnedBy
        import java.util.UUID

        @GenerateStack
        @OwnedBy("owner")
        $cached
        data class Memo(val id: UUID?, val text: String, val owner: String?)
        """.trimIndent()

    private fun photoMember(sizes: String): String =
        """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions
        import dev.daymor.ultimanexus.jvm.annotation.StoreFile
        import dev.daymor.ultimanexus.jvm.annotation.StoreFiles
        import java.util.UUID

        @GenerateStack
        @StoreFiles(
            StoreFile(name = "photo", contentTypes = ["image/png"], maxSize = "1MB", single = true),
            StoreFile(name = "thumbnail", derivedFrom = "photo", image = ImageRenditions(aspect = "1:1", $sizes)),
        )
        data class Member(val id: UUID?, val name: String)
        """.trimIndent()

    private val readOnlyRate =
        """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.CrudOperation
        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import dev.daymor.ultimanexus.jvm.annotation.Persistence
        import java.util.UUID

        @GenerateStack(operations = [CrudOperation.SAVE, CrudOperation.FIND_ALL])
        @Persistence(immutable = true)
        data class Rate(val id: UUID?, val code: String)
        """.trimIndent()

    private val unservedCampaign =
        """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.GenerateClient
        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import dev.daymor.ultimanexus.jvm.annotation.Relationship
        import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature
        import dev.daymor.ultimanexus.jvm.annotation.RelationshipType
        import java.util.UUID

        @GenerateStack
        @GenerateClient(service = "shop")
        data class Campaign(
            val id: UUID?,
            val name: String,
            @field:Relationship(type = RelationshipType.ONE_TO_MANY, generate = [RelationshipFeature.FIND])
            val vouchers: List<Voucher>,
        )

        @GenerateStack
        data class Voucher(val id: UUID?, val code: String)
        """.trimIndent()

    private val gatedVoucher =
        """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.FeatureFlag
        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import dev.daymor.ultimanexus.jvm.annotation.RateLimit
        import java.util.UUID

        @GenerateStack
        @RateLimit("100/minute")
        @FeatureFlag("vouchers")
        data class GatedVoucher(val id: UUID?, val code: String)
        """.trimIndent()

    private fun apiDeclared(declaration: String): String =
        """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.ApiMeta
        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import dev.daymor.ultimanexus.jvm.annotation.Patch
        import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy
        import java.util.UUID

        @GenerateStack
        $declaration
        data class Coupon(val id: UUID?, val code: String)
        """.trimIndent()
}
