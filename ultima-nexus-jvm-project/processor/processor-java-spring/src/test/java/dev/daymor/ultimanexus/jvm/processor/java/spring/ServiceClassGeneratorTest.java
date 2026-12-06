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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedBehaviour;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ServiceClassGenerator} verifying the
 * generated {@code @Service} class structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceClassGeneratorTest {

    /** The create operation's name. */
    private static final String SAVE_OP = "SAVE";

    /** The read-by-id operation's name. */
    private static final String FIND_BY_ID_OP = "FIND_BY_ID";

    /** Expected class declaration. */
    private static final String CLASS_DECL = "public class " + GeneratorTestHelper.ENTITY_NAME + "Service";

    /** Expected service save fragment. */
    private static final String SVC_SAVE = "ServiceSave<UUID, CompanyEntity>";

    /** Expected service find-by-ID fragment. */
    private static final String SVC_FIND_BY_ID = "ServiceFindById<UUID, CompanyEntity>";

    /** Expected generated {@code save} override delegation body line. */
    private static final String SAVE_DELEGATION = "return ServiceSave.super.save(model)";

    /** Expected generated {@code findById} override delegation body line. */
    private static final String FIND_BY_ID_DELEGATION = "return ServiceFindById.super.findById(id)";

    /** Expected generated {@code deleteById} override delegation body line. */
    private static final String DELETE_DELEGATION = "ServiceDeleteById.super.deleteById(id)";

    /** Expected generated {@code save} method signature. */
    private static final String SAVE_SIG = "public CompanyEntity save(final CompanyEntity model)";

    /** Expected generated {@code deleteById} method signature. */
    private static final String DELETE_BY_ID_SIG = "public void deleteById(final UUID id)";

    /**
     * Expected generated {@code findById} method signature emitted
     * by both the observed weave and the cache weave; matches the
     * framework's {@code InputPortFindById} shape which returns
     * the entity directly (the input port's default implementation
     * throws {@code NotFoundException} on absence rather than
     * surfacing an {@code Optional}).
     */
    private static final String FIND_BY_ID_SIG = "public CompanyEntity findById(final UUID id)";

    /** Expected by-id cache region for {@code Company} (shared across cache test groups). */
    private static final String COMPANY_REGION = "\"company\"";

    /** Expected exists-by-id cache region for {@code Company} (shared across cache test groups). */
    private static final String COMPANY_EXISTS_REGION = "\"company-exists\"";

    /** Expected {@code existsById} override signature for {@code Company} (shared across cache test groups). */
    private static final String EXISTS_BY_ID_SIG = "public boolean existsById(final UUID id)";

    /** Expected by-id {@code @CacheEvict} fragment for {@code Company} (shared across cache test groups). */
    private static final String COMPANY_BY_ID_EVICT = "@CacheEvict(cacheNames = \"company\", key = \"#id\"";

    /** Spring Cache annotation package import prefix (shared across cache test groups). */
    private static final String SPRING_CACHE_PKG = "org.springframework.cache.annotation";

    /** {@code @CacheEvict} unqualified token used in negative assertions (shared across cache test groups). */
    private static final String CACHE_EVICT_TOKEN = "@CacheEvict";

    /** Tenant-region literal used in custom-prefix assertions (shared across cache test groups). */
    private static final String TENANT_REGION_LITERAL = "tenant-companies";

    /** {@code cacheNames = } attribute-prefix fragment (shared across cache test groups). */
    private static final String CACHE_NAMES_PREFIX = "cacheNames = ";

    /** {@code @Cacheable} opening fragment (shared across cache test groups). */
    private static final String CACHEABLE_OPEN_SHARED = "@Cacheable(";

    /** {@code @CachePut} opening fragment (shared across cache test groups). */
    private static final String CACHE_PUT_OPEN_SHARED = "@CachePut(";

    /** {@code @CacheEvict} opening fragment (shared across cache test groups). */
    private static final String CACHE_EVICT_OPEN_SHARED = "@CacheEvict(";

    /** {@code @Caching} opening fragment (shared across cache test groups). */
    private static final String CACHING_OPEN_SHARED = "@Caching(";

    private static String generate(final EntityMetadata meta) {

        final JavaFile file = new ServiceClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME).generate();
        return file.toString();
    }

    private static String generateWithCountEnabled(final EntityMetadata meta) {

        final JavaFile file
            = new ServiceClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME, false, true, false).generate();
        return file.toString();
    }

    @Nested
    class AllOperationsTests {

        @Test
        void shouldGenerateServiceWithAllInterfaces() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(CLASS_DECL);
            assertThat(code).contains("@Service");
            assertThat(code).contains("@Generated");
            assertThat(code).contains(SVC_SAVE);
            assertThat(code).contains(SVC_FIND_BY_ID);
            assertThat(code).contains("ServiceExistsById<UUID>");
            assertThat(code).contains("ServiceUpdateById<UUID, CompanyEntity>");
            assertThat(code).contains("ServicePatchById<UUID, CompanyEntity>");
            assertThat(code).contains("ServiceDeleteById<UUID, CompanyEntity>");
        }

        @Test
        void shouldGenerateConstructorWithOutputPort() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("CompanyOutputPort companyOutputPort");
            assertThat(code).contains("this.companyOutputPort = companyOutputPort");
        }

        @Test
        void shouldGenerateOutputPortAccessors() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("getOutputPortSave(");
            assertThat(code).contains("getOutputPortFindById(");
            assertThat(code).contains("getOutputPortExistsById(");
            assertThat(code).contains("getOutputPortDeleteById(");
            assertThat(code).contains("getOutputPortUpdateById(");
            assertThat(code).doesNotContain("getOutputPortPartialUpdateById");
        }

        @Test
        void shouldGenerateModelClassMethod() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("getModelClass(");
            assertThat(code).contains("return CompanyEntity.class");
        }
    }

    @Nested
    class SelectiveOperationsTests {

        @Test
        void shouldOnlyIncludeSaveAndFindWhenSelected() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(SAVE_OP, FIND_BY_ID_OP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(SVC_SAVE);
            assertThat(code).contains(SVC_FIND_BY_ID);
            assertThat(code).doesNotContain("ServiceDeleteById");
            assertThat(code).doesNotContain("ServicePatchById");
        }

        @Test
        void shouldResolveTheWriteGuardsPerWriteWhenTheServiceWrites() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(SAVE_OP, FIND_BY_ID_OP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("private final ObjectProvider<WriteGuard<UUID, ")
                .contains("this.writeGuards = writeGuards;")
                .contains("return writeGuards.orderedStream().toList();");
        }

        @Test
        void shouldInjectNoWriteGuardWhenTheServiceOnlyReads() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(FIND_BY_ID_OP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).doesNotContain("WriteGuard");
        }
    }

    @Nested
    class RelationshipDelegationTests {

        /** Relationship field name. */
        private static final String DEPT = "department";

        @Test
        void shouldNotGenerateRelationshipDelegationsWhenManyToOneFindEnabled() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all(),
                List.of(GeneratorTestHelper.manyToOneProperty(DEPT, true)), SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert — M2O finder delegations are not emitted; the
            // controller composes a FilterCriterion and routes
            // through the entity's filtered findAll chain instead.
            assertThat(code).doesNotContain("findByDepartmentId");
            assertThat(code).doesNotContain("findWithRelationsByDepartmentId");
            assertThat(code).doesNotContain("countByDepartmentId");
            assertThat(code).doesNotContain("existsByDepartmentId");
        }
    }

    @Nested
    class CustomDependencyTests {

        /** Custom base interface name. */
        private static final String BASE_INTERFACE = "CompanyService";

        /** Custom dependency type for an audit service. */
        private static final CustomDependency AUDIT_DEP = new CustomDependency(
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "AuditService"), "auditService", "getAuditService");

        @Test
        void shouldGenerateFieldForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(AUDIT_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("private final AuditService auditService");
        }

        @Test
        void shouldGenerateConstructorParamForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(AUDIT_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("final AuditService auditService");
            assertThat(code).contains("this.auditService = auditService");
        }

        @Test
        void shouldGenerateGetterOverrideForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(AUDIT_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("@Override");
            assertThat(code).contains("public AuditService getAuditService()");
            assertThat(code).contains("return auditService");
        }

        @Test
        void shouldReuseExistingFieldWhenNameMatches() {

            // Arrange — "companyOutputPort" matches the service's existing field
            final CustomDependency dep
                = new CustomDependency(ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyOutputPort"),
                    "companyOutputPort", "getCompanyOutputPort");
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(dep));

            // Act
            final String code = generate(meta);

            // Assert — should have getter but NOT a duplicate field declaration
            assertThat(code).contains("public CompanyOutputPort getCompanyOutputPort()");
            final long fieldCount = code.lines().filter(l -> l.contains("private final CompanyOutputPort")).count();
            assertThat(fieldCount).isEqualTo(1);
        }
    }

    @Nested
    class ObservabilityTests {

        /** Expected start of the generated {@code @Observed} annotation. */
        private static final String OBSERVED_ANNOTATION = "@Observed(";

        private static EntityMetadata observed(final ObservedConfig config) {

            final DtoContext context
                = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(), config,
                    LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
            return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
        }

        @Test
        void shouldEmitObservedWithDerivedPrefixWhenEnabled() {

            final String code = generate(observed(new ObservedConfig(true, "", Set.of())));

            assertThat(code).contains(OBSERVED_ANNOTATION)
                .contains("name = \"company\"")
                .contains("import io.micrometer.observation.annotation.Observed;");
        }

        @Test
        void shouldEmitObservedWithExplicitPrefixWhenSpanNameSet() {

            final String code = generate(observed(new ObservedConfig(true, "billing", Set.of())));

            assertThat(code).contains(OBSERVED_ANNOTATION).contains("name = \"billing\"");
        }

        @Test
        void shouldEmitDelegatingCrudOverridesWhenEnabled() {

            final String code = generate(observed(new ObservedConfig(true, "", Set.of())));

            assertThat(code).contains(SAVE_SIG)
                .contains(SAVE_DELEGATION)
                .contains(FIND_BY_ID_SIG)
                .contains(FIND_BY_ID_DELEGATION)
                .contains(DELETE_BY_ID_SIG)
                .contains(DELETE_DELEGATION)
                .contains("return ServiceFindAll.super.findAll(query)");
        }

        @Test
        void shouldEmitOverridesOnlyForSelectedOperations() {

            final String code = generate(observed(new ObservedConfig(true, "", Set.of("save", "deleteById"))));

            assertThat(code).contains(SAVE_DELEGATION)
                .contains(DELETE_DELEGATION)
                .doesNotContain("ServiceFindById.super.findById")
                .doesNotContain("ServiceFindAll.super.findAll");
        }

        @Test
        void shouldNotEmitObservedWhenDisabled() {

            final String code = generate(observed(ObservedConfig.disabled()));

            assertThat(code).doesNotContain("@Observed")
                .doesNotContain("io.micrometer")
                .doesNotContain("ServiceSave.super.save");
        }
    }

    @Nested
    class EventsTests {

        /** Event-publisher field declaration. */
        private static final String PUBLISHER_FIELD = "private final EventPublisherPort eventPublisher;";

        /** {@code EventPublisherPort} import line. */
        private static final String PUBLISHER_IMPORT
            = "import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;";

        private static EntityMetadata events(final EventsConfig config) {

            final DtoContext context
                = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
                    ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), config);
            return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
        }

        private static EventsConfig allEvents() {

            return new EventsConfig(true, EnumSet.allOf(EventOperation.class), EventDeliveryPhase.AFTER_COMMIT, false,
                false);
        }

        @Test
        void shouldInjectPublisherAndPublishCreatedOnSaveWhenEnabled() {

            final String code = generate(events(allEvents()));

            assertThat(code).contains(PUBLISHER_FIELD)
                .contains(PUBLISHER_IMPORT)
                .contains("ServiceSave.super.saveVersioned(model)")
                .contains("eventPublisher.publish(new CompanyCreatedEvent(result.body()))")
                .contains("import com.example.event.CompanyCreatedEvent;");
        }

        @Test
        void shouldPublishUpdatedOnUpdateByIdWhenEnabled() {

            final String code = generate(events(allEvents()));

            assertThat(code).contains("ServiceUpdateById.super.updateByIdVersioned(id, model, precondition)")
                .contains("eventPublisher.publish(new CompanyUpdatedEvent(result.body()))");
        }

        @Test
        void shouldLoadSnapshotAndPublishDeletedOnDeleteByIdWhenEnabled() {

            final String code = generate(events(allEvents()));

            assertThat(code)
                .contains("final CompanyEntity snapshot = getOutputPortFindById().findById(id).orElse(null)")
                .contains("ServiceDeleteById.super.deleteById(id, precondition)")
                .contains("eventPublisher.publish(new CompanyDeletedEvent(snapshot))");
        }

        @Test
        void shouldPublishOnlySelectedOperationsWhenPublishFiltered() {

            final EventsConfig createdOnly = new EventsConfig(true, EnumSet.of(EventOperation.CREATED),
                EventDeliveryPhase.AFTER_COMMIT, false, false);

            final String code = generate(events(createdOnly));

            assertThat(code).contains("new CompanyCreatedEvent(result.body())")
                .doesNotContain("CompanyUpdatedEvent")
                .doesNotContain("CompanyDeletedEvent");
        }

        @Test
        void shouldNotInjectPublisherWhenEventsDisabled() {

            final String code = generate(events(EventsConfig.disabled()));

            assertThat(code).doesNotContain("EventPublisherPort").doesNotContain("eventPublisher");
        }
    }

    @Nested
    class CachingTests {

        /** {@code @Cacheable} import line. */
        private static final String CACHEABLE_IMPORT = "import org.springframework.cache.annotation.Cacheable;";

        /** {@code @CachePut} import line. */
        private static final String CACHE_PUT_IMPORT = "import org.springframework.cache.annotation.CachePut;";

        /** {@code @CacheEvict} import line. */
        private static final String CACHE_EVICT_IMPORT = "import org.springframework.cache.annotation.CacheEvict;";

        /** {@code @Cacheable} unqualified token used in negative assertions. */
        private static final String CACHEABLE_TOKEN = "@Cacheable";

        /** {@code @CachePut} unqualified token used in negative assertions. */
        private static final String CACHE_PUT_TOKEN = "@CachePut";

        /** SpEL key expression on {@code #id}. */
        private static final String KEY_HASH_ID = "key = \"#id\"";

        /** {@code sync = true} attribute literal. */
        private static final String SYNC_TRUE = "sync = true";

        private static EntityMetadata cached(final CachedConfig config) {

            final DtoContext context
                = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
                    ObservedConfig.disabled(), LoggedConfig.disabled(), config, EventsConfig.disabled());
            return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
        }

        private static CachedConfig enabled() {

            return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
        }

        @Test
        void shouldEmitFindByIdCacheableWithSyncAndDerivedRegion() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(CACHEABLE_IMPORT)
                .contains(CACHEABLE_OPEN_SHARED)
                .contains(CACHE_NAMES_PREFIX + COMPANY_REGION)
                .contains(KEY_HASH_ID)
                .contains(SYNC_TRUE)
                .contains(FIND_BY_ID_SIG)
                .contains(FIND_BY_ID_DELEGATION);
        }

        @Test
        void shouldEmitExistsByIdCacheableOnDistinctExistsRegion() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(EXISTS_BY_ID_SIG)
                .contains(CACHE_NAMES_PREFIX + COMPANY_EXISTS_REGION)
                .contains(CACHE_NAMES_PREFIX + COMPANY_REGION);
        }

        @Test
        void shouldEvictExistsRegionOnDeleteByIdSoStaleFlagNeverShadowsEntity() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(COMPANY_BY_ID_EVICT)
                .contains("@CacheEvict(cacheNames = \"company-exists\", allEntries = true");
        }

        @Test
        void shouldEmitSaveCachePutKeyedByResultId() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(CACHE_PUT_IMPORT)
                .contains(CACHE_PUT_OPEN_SHARED)
                .contains("key = \"#result.id\"")
                .contains(SAVE_SIG)
                .contains(SAVE_DELEGATION);
        }

        @Test
        void shouldEmitUpdateAndPatchCachePutKeyedById() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(CACHE_PUT_OPEN_SHARED)
                .contains(KEY_HASH_ID)
                .contains("public CompanyEntity updateById(final UUID id, final CompanyEntity model)")
                .contains("public CompanyEntity applyPatchById(");
        }

        @Test
        void shouldEmitDeleteByIdCacheEvictKeyedById() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(CACHE_EVICT_IMPORT)
                .contains(CACHE_EVICT_OPEN_SHARED)
                .contains(DELETE_BY_ID_SIG)
                .contains(DELETE_DELEGATION);
        }

        @Test
        void shouldHonourExplicitRegionPrefix() {

            final CachedConfig config = new CachedConfig(true, "", TENANT_REGION_LITERAL, true, true,
                CacheOperationsConfig.all(), CachedBehaviour.defaults());
            final String code = generate(cached(config));

            assertThat(code).contains(CACHE_NAMES_PREFIX + "\"" + TENANT_REGION_LITERAL + "\"")
                .doesNotContain(COMPANY_REGION);
        }

        @Test
        void shouldOmitSyncWhenStampedeProtectionDisabled() {

            final CachedConfig config = new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(),
                new CachedBehaviour(false, true, HttpCachePolicy.AUTO));
            final String code = generate(cached(config));

            assertThat(code).contains(CACHEABLE_OPEN_SHARED).doesNotContain(SYNC_TRUE);
        }

        @Test
        void shouldNeverEmitUnlessClauseGivenFindByIdReturnsEntityDirectly() {

            final String unlessToken = "unless";
            final CachedConfig enabledNulls = new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(),
                new CachedBehaviour(true, true, HttpCachePolicy.AUTO));
            final CachedConfig disabledNulls = new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(),
                new CachedBehaviour(true, false, HttpCachePolicy.AUTO));

            assertThat(generate(cached(enabledNulls))).doesNotContain(unlessToken);
            assertThat(generate(cached(disabledNulls))).doesNotContain(unlessToken);
        }

        @Test
        void shouldSkipCacheEmissionWhenServiceTierDisabled() {

            final CachedConfig config
                = new CachedConfig(true, "", "", true, false, CacheOperationsConfig.all(), CachedBehaviour.defaults());
            final String code = generate(cached(config));

            assertThat(code).doesNotContain(CACHEABLE_TOKEN)
                .doesNotContain(CACHE_PUT_TOKEN)
                .doesNotContain(CACHE_EVICT_TOKEN)
                .doesNotContain(SPRING_CACHE_PKG);
        }

        @Test
        void shouldSkipFindByIdEmissionWhenPerOperationOptedOut() {

            final CacheOperationsConfig operations = new CacheOperationsConfig(false, true, true, true, true);
            final CachedConfig config
                = new CachedConfig(true, "", "", true, true, operations, CachedBehaviour.defaults());
            final String code = generate(cached(config));

            assertThat(code).doesNotContain(FIND_BY_ID_SIG)
                .contains(CACHE_PUT_OPEN_SHARED)
                .contains(CACHE_EVICT_OPEN_SHARED);
        }

        @Test
        void shouldSkipExistsByIdEmissionWhenPerOperationOptedOut() {

            final CacheOperationsConfig operations = new CacheOperationsConfig(true, true, false, true, true);
            final CachedConfig config
                = new CachedConfig(true, "", "", true, true, operations, CachedBehaviour.defaults());
            final String code = generate(cached(config));

            assertThat(code).contains(FIND_BY_ID_SIG).doesNotContain(EXISTS_BY_ID_SIG);
        }

        @Test
        void shouldEmitNoCacheAnnotationsWhenCachedAbsent() {

            final String code = generate(cached(CachedConfig.disabled()));

            assertThat(code).doesNotContain(CACHEABLE_TOKEN)
                .doesNotContain(CACHE_PUT_TOKEN)
                .doesNotContain(CACHE_EVICT_TOKEN)
                .doesNotContain(SPRING_CACHE_PKG);
        }
    }

    /**
     * Tests for the no-arg {@code findAll()} / {@code count()}
     * cache overrides + write-side eviction wrapping.
     */
    @Nested
    class NoArgFindAllAndCountCacheTests {

        /** Quoted {@code -all} region literal for the Company entity. */
        private static final String COMPANY_ALL_REGION = "\"company-all\"";

        /** Quoted {@code -count} region literal for the Company entity. */
        private static final String COMPANY_COUNT_REGION = "\"company-count\"";

        /** Expected no-arg find-all delegation line for the Company entity. */
        private static final String FIND_ALL_DELEGATION = "return ServiceFindAll.super.findAll()";

        /** Expected no-arg count delegation line for the Company entity. */
        private static final String COUNT_DELEGATION = "return ServiceCountFiltered.super.count()";

        private static EntityMetadata cached(final CachedConfig config) {

            final DtoContext context
                = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
                    ObservedConfig.disabled(), LoggedConfig.disabled(), config, EventsConfig.disabled());
            return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
        }

        private static CachedConfig enabled() {

            return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
        }

        @Test
        void shouldEmitFindAllOverrideWhenPerOpEnabledAndFindAllExposed() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(CACHEABLE_OPEN_SHARED)
                .contains(CACHE_NAMES_PREFIX + COMPANY_ALL_REGION)
                .contains("public List<CompanyEntity> findAll()")
                .contains(FIND_ALL_DELEGATION);
        }

        @Test
        void shouldSkipCountOverrideWhenCountSurfaceAbsent() {

            final String code = generate(cached(enabled()));

            assertThat(code).doesNotContain(CACHE_NAMES_PREFIX + COMPANY_COUNT_REGION).doesNotContain(COUNT_DELEGATION);
        }

        @Test
        void shouldSkipFindAllEmissionWhenPerOperationOptedOut() {

            final CacheOperationsConfig operations = new CacheOperationsConfig(true, false, true, true, true);
            final CachedConfig config
                = new CachedConfig(true, "", "", true, true, operations, CachedBehaviour.defaults());
            final String code = generate(cached(config));

            assertThat(code).doesNotContain(CACHE_NAMES_PREFIX + COMPANY_ALL_REGION)
                .doesNotContain(FIND_ALL_DELEGATION);
        }

        @Test
        void shouldWrapSaveInCachingWhenAuxRegionActive() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(CACHING_OPEN_SHARED)
                .contains("put = @CachePut(")
                .contains("@CacheEvict(cacheNames = \"company-exists\", allEntries = true)")
                .contains("@CacheEvict(cacheNames = \"company-all\", allEntries = true)");
        }

        @Test
        void shouldWrapDeleteByIdInCachingWhenAuxRegionActive() {

            final String code = generate(cached(enabled()));

            assertThat(code).contains(CACHING_OPEN_SHARED)
                .contains(COMPANY_BY_ID_EVICT)
                .contains("@CacheEvict(cacheNames = \"company-all\", allEntries = true");
        }

        @Test
        void shouldNotWrapWritesInCachingWhenAuxRegionsAllSuppressed() {

            final CacheOperationsConfig operations = new CacheOperationsConfig(true, false, false, true, false);
            final CachedConfig config
                = new CachedConfig(true, "", "", true, true, operations, CachedBehaviour.defaults());
            final String code = generate(cached(config));

            assertThat(code).doesNotContain(CACHING_OPEN_SHARED)
                .contains(CACHE_PUT_OPEN_SHARED)
                .contains(CACHE_EVICT_OPEN_SHARED);
        }

        @Test
        void shouldEmitCountOverrideWhenPerOpEnabledAndCountSurfaceExposed() {

            final String code = generateWithCountEnabled(cached(enabled()));

            assertThat(code).contains(CACHEABLE_OPEN_SHARED)
                .contains(CACHE_NAMES_PREFIX + COMPANY_COUNT_REGION)
                .contains("public long count()")
                .contains(COUNT_DELEGATION);
        }

        @Test
        void shouldSkipCountEmissionWhenPerOperationOptedOut() {

            final CacheOperationsConfig operations = new CacheOperationsConfig(true, true, true, true, false);
            final CachedConfig config
                = new CachedConfig(true, "", "", true, true, operations, CachedBehaviour.defaults());
            final String code = generateWithCountEnabled(cached(config));

            assertThat(code).doesNotContain(CACHE_NAMES_PREFIX + COMPANY_COUNT_REGION).doesNotContain(COUNT_DELEGATION);
        }
    }

    /** Tests for the bulk-and-filtered cache eviction emissions. */
    @Nested
    class BulkAndFilteredCachingTests {

        /** Expected {@code allEntries = true} attribute literal. */
        private static final String ALL_ENTRIES = "allEntries = true";

        /** Expected EntityManager-injected field name. */
        private static final String ENTITY_MANAGER_FIELD = "entityManager";

        /** Expected EntityManager type signature. */
        private static final String ENTITY_MANAGER_SIG = "private final EntityManager entityManager";

        /** Expected L2-evict call template. */
        private static final String L2_EVICT_CALL
            = "entityManager.getEntityManagerFactory().getCache().evict(CompanyEntity.class)";

        /** All bulk + filtered operation slots used in the broad-coverage tests. */
        private static final Set<BulkOperation> ALL_BULK_OPS = EnumSet.allOf(BulkOperation.class);

        private static String generateWithBulk(final EntityMetadata meta, final BulkConfig bulkConfig) {

            final JavaFile file
                = new ServiceClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME, false, false, false, bulkConfig)
                    .generate();
            return file.toString();
        }

        private static EntityMetadata cached(final CachedConfig config) {

            final DtoContext context
                = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
                    ObservedConfig.disabled(), LoggedConfig.disabled(), config, EventsConfig.disabled());
            return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
        }

        private static CachedConfig enabledCached() {

            return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
        }

        private static CachedConfig serviceOnlyCached() {

            return new CachedConfig(true, "", "", false, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
        }

        private static BulkConfig bulkOf(final Set<BulkOperation> ops) {

            return new BulkConfig(ops, BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(), true, false);
        }

        @Test
        void shouldEmitAllEntriesCacheEvictOnSaveAll() {

            final String code = generateWithBulk(cached(enabledCached()), bulkOf(EnumSet.of(BulkOperation.SAVE_ALL)));

            assertThat(code).contains(SPRING_CACHE_PKG + ".CacheEvict")
                .contains(CACHE_NAMES_PREFIX + COMPANY_REGION)
                .contains(ALL_ENTRIES)
                .contains("public BulkResult<CompanyEntity> saveAll(")
                .contains("return ServiceSaveAll.super.saveAll(request, limits)");
        }

        @Test
        void shouldEmitAllEntriesCacheEvictOnUpdateAll() {

            final String code = generateWithBulk(cached(enabledCached()), bulkOf(EnumSet.of(BulkOperation.UPDATE_ALL)));

            assertThat(code).contains(ALL_ENTRIES)
                .contains("public BulkResult<CompanyEntity> updateAll(")
                .contains("return ServiceUpdateAll.super.updateAll(request, limits)");
        }

        @Test
        void shouldEmitAllEntriesCacheEvictOnDeleteAllById() {

            final String code
                = generateWithBulk(cached(enabledCached()), bulkOf(EnumSet.of(BulkOperation.DELETE_ALL_BY_ID)));

            assertThat(code).contains(ALL_ENTRIES)
                .contains("public BulkResult<UUID> deleteAllById(")
                .contains("return ServiceDeleteAllById.super.deleteAllById(ids, limits)");
        }

        @Test
        void shouldEmitAllEntriesCacheEvictOnPatchAll() {

            final String code = generateWithBulk(cached(enabledCached()), bulkOf(EnumSet.of(BulkOperation.PATCH_ALL)));

            assertThat(code).contains(ALL_ENTRIES)
                .contains("public BulkResult<CompanyEntity> patchAll(")
                .contains("return ServicePatchAll.super.patchAll(request, targetIds, limits)");
        }

        @Test
        void shouldEmitL2EvictionAndEntityManagerInjectionOnDeleteFiltered() {

            final String code
                = generateWithBulk(cached(enabledCached()), bulkOf(EnumSet.of(BulkOperation.DELETE_FILTERED)));

            assertThat(code).contains(ENTITY_MANAGER_SIG)
                .contains("public BulkResult<UUID> deleteAllFiltered(")
                .contains(ALL_ENTRIES)
                .contains("final BulkResult<UUID> result = ServiceDeleteFiltered.super.deleteAllFiltered(filter, "
                    + "limits)")
                .contains(L2_EVICT_CALL)
                .contains("return result");
        }

        @Test
        void shouldEmitL2EvictionAndEntityManagerInjectionOnUpdateFiltered() {

            final String code
                = generateWithBulk(cached(enabledCached()), bulkOf(EnumSet.of(BulkOperation.UPDATE_FILTERED)));

            assertThat(code).contains(ENTITY_MANAGER_SIG)
                .contains("public BulkResult<CompanyEntity> updateAllFiltered(")
                .contains("final BulkResult<CompanyEntity> result = ServiceUpdateFiltered.super.updateAllFiltered(")
                .contains(L2_EVICT_CALL);
        }

        @Test
        void shouldEmitL2EvictionAndEntityManagerInjectionOnPatchFiltered() {

            final String code
                = generateWithBulk(cached(enabledCached()), bulkOf(EnumSet.of(BulkOperation.PATCH_FILTERED)));

            assertThat(code).contains(ENTITY_MANAGER_SIG)
                .contains("public BulkResult<CompanyEntity> patchAllFiltered(")
                .contains(L2_EVICT_CALL);
        }

        @Test
        void shouldSkipL2EvictionWhenJpaTierOff() {

            final String code = generateWithBulk(cached(serviceOnlyCached()),
                bulkOf(EnumSet.of(BulkOperation.DELETE_FILTERED, BulkOperation.UPDATE_FILTERED)));

            assertThat(code).doesNotContain(ENTITY_MANAGER_SIG).doesNotContain(L2_EVICT_CALL).contains(ALL_ENTRIES);
        }

        @Test
        void shouldSkipBulkEvictWhenCachedDisabled() {

            final String code = generateWithBulk(cached(CachedConfig.disabled()), bulkOf(ALL_BULK_OPS));

            assertThat(code).doesNotContain(CACHE_EVICT_TOKEN)
                .doesNotContain(L2_EVICT_CALL)
                .doesNotContain(ENTITY_MANAGER_FIELD);
        }

        @Test
        void shouldSkipBulkEvictWhenServiceTierOff() {

            final CachedConfig jpaOnly
                = new CachedConfig(true, "", "", true, false, CacheOperationsConfig.all(), CachedBehaviour.defaults());
            final String code = generateWithBulk(cached(jpaOnly), bulkOf(ALL_BULK_OPS));

            assertThat(code).doesNotContain(CACHE_EVICT_TOKEN).doesNotContain(L2_EVICT_CALL);
        }

        @Test
        void shouldHonourExplicitRegionPrefixOnBulkEvict() {

            final CachedConfig config = new CachedConfig(true, "", TENANT_REGION_LITERAL, true, true,
                CacheOperationsConfig.all(), CachedBehaviour.defaults());
            final String code = generateWithBulk(cached(config), bulkOf(EnumSet.of(BulkOperation.SAVE_ALL)));

            assertThat(code).contains(CACHE_EVICT_TOKEN)
                .contains(TENANT_REGION_LITERAL)
                .contains(ALL_ENTRIES)
                .doesNotContain(COMPANY_REGION);
        }
    }
}
