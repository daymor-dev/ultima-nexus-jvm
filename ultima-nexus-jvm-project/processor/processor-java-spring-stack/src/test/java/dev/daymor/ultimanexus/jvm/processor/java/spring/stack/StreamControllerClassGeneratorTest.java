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
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StreamControllerClassGenerator} verifying that the
 * generated stream controller implements the base of its stack and carries
 * the ownership seams an {@code @OwnedBy} entity needs.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StreamControllerClassGeneratorTest {

    /** The package the fixture entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The fixture entity's simple name. */
    private static final String NOTE = "Note";

    /** The processor name stamped into {@code @Generated}. */
    private static final String PROCESSOR = "proc.Name";

    @Test
    void shouldImplementTheServletBaseWithTheServletScopeResolverOnBlockingEntity() {

        final String source = generate(OutputAdapterKind.JPA);

        assertThat(source).contains("implements MvcControllerStream")
            .contains("ObjectProvider<OwnershipResolver> ownershipResolverProvider")
            .contains("public OwnershipResolver ownershipResolver()")
            .contains("public OwnershipRegistry ownershipRegistry()")
            .doesNotContain("ReactiveControllerStream");
    }

    @Test
    void shouldImplementTheReactiveBaseWithTheReactiveScopeResolverOnReactiveEntity() {

        final String source = generate(OutputAdapterKind.R2DBC);

        assertThat(source).contains("implements ReactiveControllerStream")
            .contains("ObjectProvider<ReactiveScopeResolver> ownershipResolverProvider")
            .contains("public ReactiveScopeResolver ownershipScopeResolver()")
            .doesNotContain("MvcControllerStream");
    }

    private static String generate(final OutputAdapterKind output) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE, NOTE, ClassName.get(PACKAGE, NOTE), ClassName.get(PACKAGE, "NoteEntity"), DtoTypology.SAME)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/notes")
            .persistence("note", SourceKind.RECORD,
                PersistenceFlags.withOwnership(false, false, false, OwnershipConfig.none()),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .dtoContext(DtoContext.DEFAULT)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.STREAM), EnumSet.of(output)))
            .build();

        return new StreamControllerClassGenerator(metadata, PROCESSOR).generate().toString();
    }
}
