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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;
import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AiDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AiOutputPrecondition} — the compile errors a
 * {@code @CallAi} entity must satisfy and the inert behaviour for non-AI
 * entities.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AiOutputPreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Summary";

    /** The simple name of the UUID id type. */
    private static final String UUID_SIMPLE = "UUID";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "SummaryEntity";

    /** Test logical model name. */
    private static final String MODEL = "summarizer";

    /** The result field the completion is written into. */
    private static final String INTO = "result";

    /** Test request path. */
    private static final String PATH = "/summaries";

    /** The {@code java.lang} package the id and field types live in. */
    private static final String JAVA_LANG = "java.lang";

    /** A field name that does not exist on the entity. */
    private static final String MISSING_FIELD = "missing";

    /** The persistence table name. */
    private static final String TABLE = "summary";

    /** The inheritance discriminator column. */
    private static final String DTYPE = "dtype";

    /** The UUID id type a store-free entity must declare. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", UUID_SIMPLE);

    /** A non-UUID id type used to exercise the rejection. */
    private static final ClassName LONG_TYPE = ClassName.get(JAVA_LANG, "Long");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    @Test
    void shouldPassWhenUuidIdModelAndIntoFieldPresent() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = AiOutputPrecondition.check(metadata(UUID_TYPE, directive(MODEL, INTO), false), type, environment);

        assertThat(ok).as("valid store-free AI passes").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectNonUuidId() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = AiOutputPrecondition.check(metadata(LONG_TYPE, directive(MODEL, INTO), false), type, environment);

        assertThat(ok).as("non-uuid id rejected").isFalse();
        assertThat(environment.recorded().errors().getFirst()).contains(ENTITY_NAME).contains(UUID_SIMPLE);
    }

    @Test
    void shouldRejectBlankModel() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = AiOutputPrecondition.check(metadata(UUID_TYPE, directive("", INTO), false), type, environment);

        assertThat(ok).as("blank model rejected").isFalse();
        assertThat(environment.recorded().errors().getFirst()).contains(ENTITY_NAME);
    }

    @Test
    void shouldRejectUnknownIntoField() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = AiOutputPrecondition.check(metadata(UUID_TYPE, directive(MODEL, MISSING_FIELD), false), type,
            environment);

        assertThat(ok).as("unknown into field rejected").isFalse();
        assertThat(environment.recorded().errors().getFirst()).contains(MISSING_FIELD);
    }

    @Test
    void shouldAcceptStoreKeepingAiWithNonUuidId() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = AiOutputPrecondition.check(metadata(LONG_TYPE, directive(MODEL, INTO), true), type, environment);

        assertThat(ok).as("store-keeping AI accepted with the store-assigned key").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldBeInertForNonAiEntity() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = AiOutputPrecondition.check(jpaMetadata(), type, environment);

        assertThat(ok).as("non-ai entity is inert").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static AiDirective directive(final String model, final String into) {

        return new AiDirective(model, AiCapability.COMPLETION, "Summarize: {body}", "", into, false);
    }

    private static EntityMetadata metadata(final ClassName idType, final AiDirective directive, final boolean store) {

        final Set<OutputAdapterKind> outputs = EnumSet.of(OutputAdapterKind.AI);

        if (store) {

            outputs.add(OutputAdapterKind.JPA);
        }
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), outputs,
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, directive);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(resultProperty()), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DTYPE, ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    private static EntityMetadata jpaMetadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(LONG_TYPE, LONG_TYPE)
            .propertyCatalog(List.of(resultProperty()), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DTYPE, ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static PropertyDescriptor resultProperty() {

        return new PropertyDescriptor(INTO, (TypeName) ClassName.get(JAVA_LANG, "String"), List.of(), false, false,
            false, null);
    }
}
