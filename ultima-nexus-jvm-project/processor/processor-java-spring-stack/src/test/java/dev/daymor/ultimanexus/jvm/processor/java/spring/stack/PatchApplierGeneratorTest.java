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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PatchApplierGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchApplierGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Quote";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "QuoteEntity";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The request path the entity is exposed at. */
    private static final String PATH = "/quotes";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The state field of the state-machine fixture. */
    private static final String STATE_FIELD = "status";

    /** The showcase entity's generated mapper. */
    private static final ClassName QUOTE_ENTITY_MAPPER = ClassName.get(PACKAGE_NAME, "QuoteEntityMapper");

    /** The showcase entity's DTO mapper. */
    private static final ClassName QUOTE_DTO_MAPPER = ClassName.get(PACKAGE_NAME, "QuoteDtoMapper");

    /** The to-one reference to the entity's own type. */
    private static final String PARENT_FIELD = "parent";

    /** The refusal a merge patch of a to-one answers with. */
    private static final String MERGE_PATCH_REFUSAL = "Merge Patch on relationship field 'author' is not supported";

    /** The to-one reference field. */
    private static final String AUTHOR_FIELD = "author";

    /** The entity's own DTO. */
    private static final ClassName QUOTE_DTO = ClassName.get(PACKAGE_NAME, "QuoteDto");

    /** The to-one property of the reference fixtures. */
    private static final String SESSION_FIELD = "session";

    /** The source record a plain-record reference points at. */
    private static final String SESSION_SOURCE = "Session";

    /** The scalar every fixture carries. */
    private static final PropertyDescriptor SYMBOL
        = new PropertyDescriptor("symbol", STRING_TYPE, List.of(), false, false, false, null);

    @Test
    void shouldTargetTheEntityWhenTheStackIsReactiveAndTheTopologyIsSplit() {

        final String code = generate(InputAdapterKind.REACTIVE_REST, OutputAdapterKind.R2DBC);

        assertThat(code).as("the reactive service, ports and controller all bind the entity, so the applier must match")
            .contains("implements PatchApplier<QuoteEntity>")
            .doesNotContain("PatchApplier<QuoteModel>");
    }

    @Test
    void shouldTargetTheDomainTypeWhenTheStackIsBlockingAndTheTopologyIsSplit() {

        final String code = generate(InputAdapterKind.REST, OutputAdapterKind.JPA);

        assertThat(code).as("the blocking service speaks the application-layer domain type")
            .contains("implements PatchApplier<QuoteModel>");
    }

    @Test
    void shouldSwapReferenceToPlainRecordAsItsModel() {

        final String code = new PatchApplierGenerator(
            metadata(InputAdapterKind.REST, OutputAdapterKind.JPA, List.of(SYMBOL, authorReference())), PROCESSOR_NAME)
            .generate()
            .toString();

        // The model holds the related model, whose builder a swap can rebuild from the loaded row's id.
        assertThat(code).contains("builder.author(AuthorModel.builder().id(loadReferenceByPatchId(AuthorEntity.class")
            .contains("private <T> T loadReferenceByPatchId(");
    }

    @Test
    void shouldSwapToOneByIdUnderMergePatchWhenTheEntityIsServedWithoutDto() {

        final EntityMetadata metadata
            = metadataBuilder(InputAdapterKind.REST, OutputAdapterKind.JPA, List.of(SYMBOL, authorReference()))
                .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                    ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE), DtoTypology.SAME)
                .build();

        final String code = new PatchApplierGenerator(metadata, PROCESSOR_NAME).generate().toString();

        assertThat(code).as("RFC 7396 names the related row by id like RFC 6902 does")
            .contains("builder.author(loadReferenceByPatchId(AuthorEntity.class, wireRef.get(\"id\")))")
            .contains("builder.author(null)")
            .doesNotContain(MERGE_PATCH_REFUSAL);
    }

    @Test
    void shouldRefuseToOneUnderMergePatchWhenTheDomainModelIsPatched() {

        final String code = new PatchApplierGenerator(
            metadata(InputAdapterKind.REST, OutputAdapterKind.JPA, List.of(SYMBOL, authorReference())), PROCESSOR_NAME)
            .generate()
            .toString();

        assertThat(code).contains(MERGE_PATCH_REFUSAL);
    }

    // The partial is the entity's own DTO, whose parent is a DTO too: copying it into the domain builder as is
    // would not compile, so the reference is rebuilt from its id like any other to-one.
    @Test
    void shouldRebuildTheReferenceOfAnEntityThatReferencesItsOwnType() {

        final ClassName quote = ClassName.get(PACKAGE_NAME, ENTITY_NAME);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE),
                quote, QUOTE_ENTITY_MAPPER, null, InverseReads.NONE),
            new RelationshipMapping(false, "", PARENT_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final PropertyDescriptor parent
            = new PropertyDescriptor(PARENT_FIELD, quote, List.of(), false, false, false, relationship);
        final DtoTypology single = DtoTypology.single(QUOTE_DTO, quote, QUOTE_DTO_MAPPER, QUOTE_ENTITY_MAPPER);
        final EntityMetadata metadata
            = metadataBuilder(InputAdapterKind.REST, OutputAdapterKind.JPA, List.of(SYMBOL, parent))
                .naming(PACKAGE_NAME, ENTITY_NAME, quote, ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE), single)
                .build();

        final String code = new PatchApplierGenerator(metadata, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("builder.parent(source.parent() == null ? null : Quote.builder().id(")
            .doesNotContain("builder.parent(source.parent());");
    }

    // The related type is a plain source record with no distinct model: the patch record carries it as declared, and a
    // record answers id(), not getId().
    @Test
    void shouldReadTheIdOfPlainRecordReferencesThroughTheirRecordAccessor() {

        final String code = rebuiltReference(ClassName.get(PACKAGE_NAME, SESSION_SOURCE));

        assertThat(code).contains("builder.session(source.session() == null ? null : SessionEntity.builder()"
            + ".id(source.session().id()).build())").doesNotContain("source.session().getId()");
    }

    // A related type that is not the source record, such as a generated model, keeps the bean accessor.
    @Test
    void shouldReadTheIdOfGeneratedModelReferencesThroughTheirGetter() {

        final String code = rebuiltReference(ClassName.get(PACKAGE_NAME, "SessionModel"));

        assertThat(code).contains(".id(source.session().getId()).build())");
    }

    private static String rebuiltReference(final ClassName held) {

        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, "SessionEntity"),
                ClassName.get(PACKAGE_NAME, SESSION_SOURCE), null, null, InverseReads.NONE),
            new RelationshipMapping(false, "", SESSION_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final PropertyDescriptor session
            = new PropertyDescriptor(SESSION_FIELD, held, List.of(), false, false, false, relationship);
        final DtoTypology single = DtoTypology.single(QUOTE_DTO, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
            QUOTE_DTO_MAPPER, QUOTE_ENTITY_MAPPER);
        final EntityMetadata metadata
            = metadataBuilder(InputAdapterKind.REACTIVE_REST, OutputAdapterKind.R2DBC, List.of(SYMBOL, session))
                .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                    ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE), single)
                .build();

        return new PatchApplierGenerator(metadata, PROCESSOR_NAME).generate().toString();
    }

    @Test
    void shouldRefuseEveryPatchOfTheStateFieldWhenTheEntityDeclaresStateMachine() {

        final ClassName status = ClassName.get(PACKAGE_NAME, "QuoteStatus");
        final PropertyDescriptor state
            = new PropertyDescriptor(STATE_FIELD, status, List.of(), true, false, false, null);
        final EntityMetadata metadata
            = metadataBuilder(InputAdapterKind.REST, OutputAdapterKind.JPA, List.of(SYMBOL, state))
                .stateMachine(new StateMachineDescriptor(STATE_FIELD, status, false,
                    List.of(new TransitionDescriptor("DRAFT", "publish", "PUBLISHED", "", null))))
                .build();

        final String code = new PatchApplierGenerator(metadata, PROCESSOR_NAME).generate().toString();

        assertThat(code).as("a merge patch and every JSON Patch verb refuse the state with the events that move it")
            .contains("case \"status\" -> throw new InvalidPatchOperationException(\"'status' changes only through "
                + "its transitions (publish) and cannot be patched.\");")
            .doesNotContain("builder.status(");
    }

    private static String generate(final InputAdapterKind input, final OutputAdapterKind output) {

        return new PatchApplierGenerator(metadata(input, output, List.of(SYMBOL)), PROCESSOR_NAME).generate()
            .toString();
    }

    private static PropertyDescriptor authorReference() {

        final ClassName author = ClassName.get(PACKAGE_NAME, "Author");
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, "AuthorEntity"),
                author, ClassName.get(PACKAGE_NAME, "AuthorEntityMapper"), ClassName.get(PACKAGE_NAME, "AuthorModel"),
                InverseReads.NONE),
            new RelationshipMapping(false, "", AUTHOR_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);

        return new PropertyDescriptor(AUTHOR_FIELD, author, List.of(), false, false, false, relationship);
    }

    private static EntityMetadata metadata(
        final InputAdapterKind input, final OutputAdapterKind output, final List<PropertyDescriptor> properties) {

        return metadataBuilder(input, output, properties).build();
    }

    private static EntityMetadataBuilder metadataBuilder(
        final InputAdapterKind input, final OutputAdapterKind output, final List<PropertyDescriptor> properties) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(input), EnumSet.of(output),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final DtoTypology typology = DtoTypology.split(ClassName.get(PACKAGE_NAME, "QuoteRequest"),
            ClassName.get(PACKAGE_NAME, "QuoteResponse"), null, ClassName.get(PACKAGE_NAME, "QuoteModel"),
            QUOTE_DTO_MAPPER, QUOTE_ENTITY_MAPPER);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("quote", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan);
    }
}
