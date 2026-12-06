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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ActionCatalog} and {@link ActionDescriptor}
 * shape helpers.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionCatalogTest {

    /** A domain entity type used as an action return type. */
    private static final ClassName ORDER = ClassName.get("com.example", "Order");

    /** The action name and path segment used across the fixtures. */
    private static final String SHIP = "ship";

    private static ActionDescriptor descriptor(final ActionShape shape, final TypeName returnType) {

        final ActionEndpoint endpoint = new ActionEndpoint(SHIP, "POST", "", List.of(), false, "", "AUTO");
        return ActionDescriptor.of(SHIP, shape, List.of(), returnType, endpoint);
    }

    @Test
    void shouldReportEmptyForTheNoneSentinel() {

        assertThat(ActionCatalog.NONE.isEmpty()).isTrue();
        assertThat(ActionCatalog.NONE.actions()).isEmpty();
    }

    @Test
    void shouldReportNonEmptyWhenActionsPresent() {

        final ActionCatalog catalog = ActionCatalog.of(List.of(descriptor(ActionShape.SELF_MUTATION, ORDER)));

        assertThat(catalog.isEmpty()).isFalse();
        assertThat(catalog.actions()).hasSize(1);
    }

    @Test
    void shouldClassifySelfMutationAsTargetOperatingAndPersisting() {

        final ActionDescriptor action = descriptor(ActionShape.SELF_MUTATION, ORDER);

        assertThat(action.operatesOnTarget()).isTrue();
        assertThat(action.persistsResult()).isTrue();
    }

    @Test
    void shouldClassifyQueryAsTargetOperatingButNotPersisting() {

        final ActionDescriptor action = descriptor(ActionShape.QUERY, TypeName.INT);

        assertThat(action.operatesOnTarget()).isTrue();
        assertThat(action.persistsResult()).isFalse();
    }

    @Test
    void shouldClassifyStaticFactoryAsNotTargetOperatingButPersisting() {

        final ActionDescriptor action = descriptor(ActionShape.STATIC_FACTORY, ORDER);

        assertThat(action.operatesOnTarget()).isFalse();
        assertThat(action.persistsResult()).isTrue();
    }

    @Test
    void shouldClassifyVoidAsTargetOperatingButNotPersisting() {

        final ActionDescriptor action = descriptor(ActionShape.VOID, TypeName.VOID);

        assertThat(action.operatesOnTarget()).isTrue();
        assertThat(action.persistsResult()).isFalse();
    }

    @Test
    void shouldReportStaticFactoryAsStatic() {

        assertThat(descriptor(ActionShape.STATIC_FACTORY, ORDER).isStatic()).isTrue();
    }

    @Test
    void shouldReportInstanceShapesAsNonStatic() {

        assertThat(descriptor(ActionShape.SELF_MUTATION, ORDER).isStatic()).isFalse();
        assertThat(descriptor(ActionShape.QUERY, TypeName.INT).isStatic()).isFalse();
        assertThat(descriptor(ActionShape.VOID, TypeName.VOID).isStatic()).isFalse();
    }

    @Test
    void shouldClassifyStaticQueryAsStaticNonTargetNonPersisting() {

        final ActionDescriptor action = descriptor(ActionShape.STATIC_QUERY, TypeName.BOOLEAN);

        assertThat(action.isStatic()).isTrue();
        assertThat(action.operatesOnTarget()).isFalse();
        assertThat(action.persistsResult()).isFalse();
    }
}
