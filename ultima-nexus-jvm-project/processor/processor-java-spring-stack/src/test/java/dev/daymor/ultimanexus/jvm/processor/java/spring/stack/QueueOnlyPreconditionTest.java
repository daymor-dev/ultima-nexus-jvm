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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link QueueOnlyPrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class QueueOnlyPreconditionTest {

    /** The music package literal. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The entity literal. */
    private static final String ENTITY_NAME = "PlayEvent";

    /** The compose renderer key. */
    private static final String COMPOSE = "compose";

    /** The htmx renderer key. */
    private static final String HTMX = "htmx";

    /** The resource name. */
    private static final String PLAYS = "plays";

    /** The id type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldRefuseQueueOnlyWithoutTheComposeRenderer() {

        assertThat(errors(HTMX, CrudOperationSet.all())).singleElement().asString().contains("\"compose\" backend");
    }

    @Test
    void shouldRefuseQueueOnlyOnAnEntityThatExposesNoCreate() {

        assertThat(errors(COMPOSE, CrudOperationSet.of("FIND_ALL"))).singleElement()
            .asString()
            .contains("exposes no create");
    }

    @Test
    void shouldAcceptQueueOnlyOnComposeEntityThatExposesCreate() {

        assertThat(errors(COMPOSE, CrudOperationSet.all())).isEmpty();
    }

    // queueOnly implies an offline repository, so offline need not be stated beside it.
    private static List<String> errors(final String renderer, final CrudOperationSet operations) {

        final FrontendDirective directive
            = FrontendDirective.of(PLAYS, FrontendDirective.CLIENT_ACCESS, List.of(renderer), false, false)
                .withQueueOnly(true);
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive,
            null, null, null);
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(), List.of())
            .api(operations, PLAYS)
            .adapterPlan(plan)
            .build();
        final List<String> found = new ArrayList<>();

        QueueOnlyPrecondition.validate(metadata, FrontendViewModel.of(metadata, Set.of()), found::add);

        return found;
    }
}
