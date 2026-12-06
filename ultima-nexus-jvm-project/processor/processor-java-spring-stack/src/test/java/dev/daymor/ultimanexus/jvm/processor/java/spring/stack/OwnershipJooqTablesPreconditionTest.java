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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link OwnershipStorePrecondition#checkJooqTables} refuses an owned jOOQ entity whose generated
 * {@code Tables} class does not exist, instead of letting it compile with no owner eraser.
 *
 * <p>
 * The jOOQ owner eraser is written against {@code Tables}; without one the entity would compile with no
 * eraser at all and erasing its owner would leave the rows behind.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipJooqTablesPreconditionTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The owned entity's simple name. */
    private static final String NOTE_NAME = "Note";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The processor option naming the {@code Tables} package. */
    private static final String TABLES_OPTION = "ultimanexus.jooq.tables.package";

    @Test
    void shouldRefuseOwnedJooqEntityWhenNoTablesClassExists() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(checkTables(note(OutputAdapterKind.JOOQ, withDto(), true), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("com.example.jooq.Tables")
            .contains("owner eraser")
            .contains(TABLES_OPTION);
    }

    @Test
    void shouldAcceptOwnedJooqEntityWhenTablesClassExists() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(PACKAGE + ".jooq.Tables", SourceShape.CONCRETE_CLASS, List.of(), List.of()))
            .build();

        assertThat(checkTables(note(OutputAdapterKind.JOOQ, withDto(), true), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldLookForTablesInTheConfiguredPackage() {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption(TABLES_OPTION, "com.example.generated").build();

        assertThat(checkTables(note(OutputAdapterKind.JOOQ, withDto(), true), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("com.example.generated.Tables");
    }

    @Test
    void shouldNotRequireTablesInTheSchemaExtractionPass() {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption("ultimanexus.persist.phase", "migrations").build();

        assertThat(checkTables(note(OutputAdapterKind.JOOQ, withDto(), true), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldNotRequireTablesOfAnEntityStoredElsewhere() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(checkTables(note(OutputAdapterKind.JDBC, DtoTypology.SAME, true), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldNotRequireTablesOfAnEntityThatIsNotOwned() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(checkTables(note(OutputAdapterKind.JOOQ, withDto(), false), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static boolean checkTables(final EntityMetadata metadata, final FakeSourceEnvironment environment) {

        return OwnershipStorePrecondition.checkJooqTables(metadata,
            FakeSourceType.of(PACKAGE + '.' + NOTE_NAME, SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static DtoTypology withDto() {

        return DtoTypology.single(ClassName.get(PACKAGE, "NoteDto"), ClassName.get(PACKAGE, NOTE_NAME),
            ClassName.get(PACKAGE, "NoteDtoMapper"), ClassName.get(PACKAGE, "NoteEntityMapper"));
    }

    private static EntityMetadata note(final OutputAdapterKind store, final DtoTypology typology, final boolean owned) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final OwnershipConfig ownership;

        if (owned) {

            ownership = new OwnershipConfig(true, OWNER, List.of(), true, "", "");
        } else {

            ownership = OwnershipConfig.none();
        }
        return EntityMetadata.builder()
            .naming(PACKAGE, NOTE_NAME, ClassName.get(PACKAGE, NOTE_NAME), ClassName.get(PACKAGE, "NoteEntity"),
                typology)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/notes")
            .persistence("note", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor(OWNER, ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store)))
            .build();
    }
}
