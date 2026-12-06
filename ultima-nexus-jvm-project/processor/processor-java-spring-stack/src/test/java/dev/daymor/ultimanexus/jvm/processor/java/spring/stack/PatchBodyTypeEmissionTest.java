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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.CliDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the command-line and message-driven patch bindings hand their dispatcher the type the entity's patch
 * applier merges from.
 *
 * <p>
 * An entity with a unified DTO has a patch applier reading the DTO, so a dispatcher rebuilding the domain model
 * for the patch would fail the applier's cast at runtime; the generated binding names the DTO instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchBodyTypeEmissionTest {

    /** The package the generated types live in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The processor name recorded in the generated code. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The entity's simple name. */
    private static final String ENTITY = "Ledger";

    /** What precedes the body type in the generated patch binding. */
    private static final String APPLIER_AND = "patchApplier, ";

    /** The unified DTO the patch applier merges from. */
    private static final String DTO_CLASS = "LedgerDto.class";

    /** The model class the dispatcher is otherwise bound to, the entity itself when there is no DTO. */
    private static final String MODEL_CLASS = "LedgerEntity.class";

    @Test
    void shouldBindTheCommandLinePatchToTheUnifiedDtoWhenTheEntityHasOne() {

        final String code
            = new CliCommandConfigGenerator(metadata(cliPlan(), true), PROCESSOR_NAME).generate().toString();

        assertThat(code).contains(APPLIER_AND + DTO_CLASS);
    }

    @Test
    void shouldBindTheCommandLinePatchToTheModelWhenTheEntityHasNoDto() {

        final String code
            = new CliCommandConfigGenerator(metadata(cliPlan(), false), PROCESSOR_NAME).generate().toString();

        assertThat(code).doesNotContain(DTO_CLASS);
        assertThat(code).contains(APPLIER_AND + MODEL_CLASS);
    }

    @Test
    void shouldBindTheMessagePatchToTheUnifiedDtoWhenTheEntityHasOne() {

        final String code = messagingCode(true);

        assertThat(code).contains(APPLIER_AND + DTO_CLASS);
    }

    @Test
    void shouldBindTheMessagePatchToTheModelWhenTheEntityHasNoDto() {

        final String code = messagingCode(false);

        assertThat(code).doesNotContain(DTO_CLASS);
        assertThat(code).contains(APPLIER_AND + MODEL_CLASS);
    }

    private static String messagingCode(final boolean withDto) {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.JPA));
        return new MessageConsumerConfigGenerator(metadata(plan, withDto), BulkConfig.disabled(), PROCESSOR_NAME)
            .generate()
            .toString();
    }

    private static AdapterPlan cliPlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.CLI), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null,
            new CliDirective("", EnumSet.noneOf(CrudOperation.class)));
    }

    private static EntityMetadata metadata(final AdapterPlan plan, final boolean withDto) {

        final ClassName domain = ClassName.get(PACKAGE_NAME, ENTITY);
        final ClassName entity = ClassName.get(PACKAGE_NAME, ENTITY + "Entity");
        final ClassName uuid = ClassName.get(UUID.class);
        final EntityMetadataBuilder builder = EntityMetadata.builder();

        if (withDto) {

            builder.naming(PACKAGE_NAME, ENTITY, domain, entity,
                DtoTypology.single(ClassName.get(PACKAGE_NAME, ENTITY + "Dto"), domain,
                    ClassName.get(PACKAGE_NAME, ENTITY + "DtoMapper"),
                    ClassName.get(PACKAGE_NAME, ENTITY + "EntityMapper")));
        } else {

            builder.naming(PACKAGE_NAME, ENTITY, domain, entity);
        }
        return builder.idTypeInfo(uuid, uuid)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/ledgers")
            .persistence("ledger", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
