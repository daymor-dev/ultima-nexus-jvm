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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.DeleteFileCascade;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveServiceClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
class ReactiveServiceClassGeneratorTest {

    /** The accessor of the read port a conditional write loads the stored row through. */
    private static final String FIND_ACCESSOR
        = "ReactiveOutputPortFindById<UUID, AccountEntity> getReactiveOutputPortFindById()";

    /** The hook reading the freshness coordinates off the loaded row. */
    private static final String SNAPSHOT_HOOK = "public VersionSnapshot versionSnapshotOf(final AccountEntity model)";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "AccountEntity";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The request path the entity is exposed at. */
    private static final String PATH = "/accounts";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The object store type, which only an entity with attachments injects. */
    private static final String FILE_PORT = "FileStoragePort";

    /** The attachment services, which only an entity with attachments injects. */
    private static final String ATTACHMENTS = "FileAttachments";

    /** The seam an entity with attachments overrides. */
    private static final String SEAM = "cascadeDelete";

    /** The cover attachment, which has a rendition derived from it. */
    private static final String COVER = "cover";

    /** The operation key of the find-by-id port. */
    private static final String FIND_BY_ID = "FIND_BY_ID";

    /** The update-by-id service interface. */
    private static final String UPDATE_SERVICE = "ReactiveServiceUpdateById<UUID, AccountEntity>";

    /** The update operation name. */
    private static final String UPDATE_OP = "UPDATE_BY_ID";

    /** The delete operation name. */
    private static final String DELETE_OP = "DELETE_BY_ID";

    /** The save operation name. */
    private static final String SAVE = "SAVE";

    @Test
    void shouldImplementReactiveServiceInterfacesWhenGenerating() {

        final String code = generate();

        assertThat(code).as("class").contains("class AccountService");
        assertThat(code).as("stereotype").contains("@Service");
        assertThat(code).as("save service").contains("ReactiveServiceSave<UUID, AccountEntity>");
        assertThat(code).as("find-by-id service").contains("ReactiveServiceFindById<UUID, AccountEntity>");
        assertThat(code).as("exists service").contains("ReactiveServiceExistsById<UUID>");
        assertThat(code).as("update service").contains(UPDATE_SERVICE);
        assertThat(code).as("delete service").contains("ReactiveServiceDeleteById<UUID, AccountEntity>");
        assertThat(code).as("find-all service").contains("ReactiveServiceFindAllFiltered<UUID, AccountEntity>");
        assertThat(code).as("count service").contains("ReactiveServiceCountFiltered<UUID>");
    }

    @Test
    void shouldSupplyModelClassWhenGeneratingAnEntityThatCanBeNotFound() {

        final String code = generate();

        assertThat(code).as("the services name the entity in a NotFoundException")
            .contains("public Class<AccountEntity> getModelClass()")
            .contains("return AccountEntity.class;");
    }

    @Test
    void shouldSupplyOutputPortThroughAccessorsWhenGenerating() {

        final String code = generate();

        assertThat(code).as("injects output port").contains("AccountOutputPort outputPort");
        assertThat(code).as("save accessor")
            .contains("ReactiveOutputPortSave<AccountEntity> getReactiveOutputPortSave()");
        assertThat(code).as("find-all accessor method").contains("getReactiveOutputPortFindAllFiltered(");
        assertThat(code).as("find-all accessor return type")
            .contains("ReactiveOutputPortFindAllFiltered<UUID, AccountEntity>");
        assertThat(code).as("count accessor")
            .contains("ReactiveOutputPortCountFiltered<UUID> getReactiveOutputPortCountFiltered()");
        assertThat(code).as("returns the field").contains("return outputPort;");
    }

    @Test
    void shouldInjectTheWriteTransactionWhenTheServiceWrites() {

        final String code = generate();

        assertThat(code).as("the seam is a field").contains("private final ReactiveWriteTransaction writeTransaction;");
        assertThat(code).as("injected through the constructor")
            .contains("final ReactiveWriteTransaction writeTransaction,");
        assertThat(code).as("the write guards resolved per write, in their order")
            .contains("final ObjectProvider<ReactiveWriteGuard<UUID, AccountEntity>> writeGuards)")
            .contains("public List<ReactiveWriteGuard<UUID, AccountEntity>> getReactiveWriteGuards()")
            .contains("this.writeGuards = writeGuards;")
            .contains("return writeGuards.orderedStream().toList();");
        assertThat(code).as("and handed to the inherited write defaults")
            .contains("public ReactiveWriteTransaction getWriteTransaction()");
        assertThat(code).as("never the annotation, which cannot reach inside a Flow.Publisher")
            .doesNotContain("@Transactional");
    }

    @Test
    void shouldLeaveTheWriteTransactionOutWhenTheEntityIsReadOnly() {

        final String code = new ReactiveServiceClassGenerator(metadata(CrudOperationSet.of(FIND_BY_ID, "FIND_ALL")),
            PROCESSOR_NAME, true, false).generate().toString();

        assertThat(code).as("a read-only service opens no transaction").doesNotContain("ReactiveWriteTransaction");
    }

    @Test
    void shouldImplementAggregateServiceWhenAggregateSurfaceEnabled() {

        final String code
            = new ReactiveServiceClassGenerator(metadata(), PROCESSOR_NAME, true, true).generate().toString();

        assertThat(code).contains("ReactiveServiceAggregateFiltered<UUID>")
            .contains("ReactiveOutputPortAggregateFiltered<UUID> getReactiveOutputPortAggregateFiltered()");
    }

    @Test
    void shouldLeaveAggregateOutWhenAggregateSurfaceDisabled() {

        final String code = generate();

        assertThat(code).doesNotContain("Aggregate");
    }

    @Test
    void shouldOfferCompareAndSetWhenEntityIsUpdatableOnR2dbc() {

        final String code = generate();

        assertThat(code).as("the service decides the condition in the store's own write")
            .contains("ReactiveServiceUpdateByIdIf<UUID, AccountEntity>")
            .contains("ReactiveOutputPortUpdateByIdIf<UUID, AccountEntity> getReactiveOutputPortUpdateByIdIf()");
    }

    @Test
    void shouldReadTheStoredRowWhenTheEntityCanBeUpdated() {

        final String code = new ReactiveServiceClassGenerator(
            metadata(CrudOperationSet.of(SAVE, UPDATE_OP), PersistenceFlags.of(false, true, false)), PROCESSOR_NAME,
            true, false).generate().toString();

        assertThat(code)
            .as("a PUT with If-Unmodified-Since loads the stored row, so an update-only entity needs the port")
            .contains(FIND_ACCESSOR)
            .contains(SNAPSHOT_HOOK);
    }

    @Test
    void shouldReadTheStoredRowWhenTheEntityCanBeDeleted() {

        final String code = new ReactiveServiceClassGenerator(
            metadata(CrudOperationSet.of(SAVE, DELETE_OP), PersistenceFlags.of(true, true, false)), PROCESSOR_NAME,
            true, false).generate().toString();

        assertThat(code).as("a DELETE with If-Match or If-Unmodified-Since loads the stored row first")
            .contains(FIND_ACCESSOR)
            .contains(SNAPSHOT_HOOK);
    }

    @Test
    void shouldRequireNoReadPortWhenTheOutputAdapterHasNone() {

        final AdapterPlan messaging = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST),
            EnumSet.of(OutputAdapterKind.MESSAGING_REACTIVE), EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null);

        final String code = new ReactiveServiceClassGenerator(
            metadata(CrudOperationSet.of(SAVE, "EXISTS_BY_ID", UPDATE_OP, DELETE_OP), PersistenceFlags.NONE, messaging),
            PROCESSOR_NAME, true, false).generate().toString();

        assertThat(code).as("a messaging output port has no find-by-id, so the service must not return it as one")
            .contains(UPDATE_SERVICE)
            .doesNotContain("getReactiveOutputPortFindById");
    }

    @Test
    void shouldLeaveCompareAndSetOutWhenEntityCannotBeUpdated() {

        final String code
            = new ReactiveServiceClassGenerator(metadata(CrudOperationSet.of(SAVE, FIND_BY_ID, DELETE_OP)),
                PROCESSOR_NAME, true, false).generate().toString();

        assertThat(code).as("a conditional replacement is still a replacement").doesNotContain("UpdateByIdIf");
    }

    @Test
    void shouldDeleteTheFilesWithTheRowWhenTheEntityHasAttachments() {

        final String code = generateWithFiles(PersistenceFlags.NONE);

        assertThat(code).as("the object store and each attachment service are injected")
            .contains("private final ReactiveFileStoragePort fileStoragePort;")
            .contains("private final AccountAudioFileAttachments accountAudioFileAttachments;")
            .contains("private final AccountCoverFileAttachments accountCoverFileAttachments;")
            .contains("final ReactiveFileStoragePort fileStoragePort")
            .doesNotContain("CoverRendition");
        assertThat(code).as("the delete service's seam is overridden")
            .contains("public Flow.Publisher<Void> cascadeDelete(")
            .contains("Supplier<Flow.Publisher<Void>> delete")
            .contains("R2dbcFileErasure.cascade(fileStoragePort, id,")
            .contains("List.of(accountAudioFileAttachments::detachAll, accountCoverFileAttachments::detachAll)")
            .contains("ReactorFlow.toMono(delete.get())");
    }

    @Test
    void shouldLeaveTheFilesAloneWhenTheEntityIsSoftDeleted() {

        final String code = generateWithFiles(PersistenceFlags.of(false, false, true));

        assertThat(code).doesNotContain(FILE_PORT).doesNotContain(ATTACHMENTS).doesNotContain(SEAM);
    }

    @Test
    void shouldInjectNoFileServiceWhenTheEntityHasNoAttachments() {

        final String code = generate();

        assertThat(code).doesNotContain(FILE_PORT).doesNotContain(ATTACHMENTS).doesNotContain(SEAM);
    }

    private static String generateWithFiles(final PersistenceFlags flags) {

        final EntityMetadata entity = metadata(CrudOperationSet.all(), flags);

        return DeleteFileCascade.of(entity, files())
            .applyTo(new ReactiveServiceClassGenerator(entity, PROCESSOR_NAME, true, false).generate())
            .toString();
    }

    // An uploaded audio attachment and a cover with a rendition derived from it: only the uploaded ones have a
    // service to call, the derived files go with their source.
    private static StoreFileConfigs files() {

        final StoreFileConfig audio = new StoreFileConfig(true, "audio", "", "", List.of(), FileDisposition.AUTO);
        final StoreFileConfig cover = new StoreFileConfig(true, COVER, "", "", List.of(), FileDisposition.AUTO);
        final StoreFileConfig rendition = new StoreFileConfig(true, "coverRendition", "", "", List.of(),
            FileDisposition.AUTO, AttachmentRole.derived(COVER, "com.example.CoverRenditions"));

        return new StoreFileConfigs(List.of(audio, cover, rendition));
    }

    private static String generate() {

        return new ReactiveServiceClassGenerator(metadata(), PROCESSOR_NAME, true, false).generate().toString();
    }

    private static EntityMetadata metadata() {

        return metadata(CrudOperationSet.all());
    }

    private static EntityMetadata metadata(final CrudOperationSet operations) {

        return metadata(operations, PersistenceFlags.NONE);
    }

    private static EntityMetadata metadata(final CrudOperationSet operations, final PersistenceFlags flags) {

        return metadata(operations, flags,
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null));
    }

    private static EntityMetadata metadata(
        final CrudOperationSet operations, final PersistenceFlags flags, final AdapterPlan plan) {

        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor("reference", STRING_TYPE, List.of(), false, false, false, null));
        final TypeName idType = UUID_TYPE;
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(operations, PATH)
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
