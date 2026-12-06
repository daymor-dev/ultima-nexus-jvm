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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive bulk replace, patch and delete the controller and service generators emit.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveBulkOperationsGeneratorTest {

    /** Matches the runs of whitespace the code printer inserts. */
    private static final String WHITESPACE = "\\s+";

    @Test
    @DisplayName("Should serve the bulk replace route and implement its service mixin")
    void shouldServeTheBulkReplaceWhenUpdateAllIsRequested() {

        final String controller = controller(BulkOperation.UPDATE_ALL);
        final String service = service(BulkOperation.UPDATE_ALL);

        assertThat(controller)
            .contains("ReactiveControllerUpdateAll<UUID, AccountEntity, AccountEntity, AccountEntity>")
            .contains("ReactiveInputPortUpdateAll<UUID, AccountEntity> getReactiveInputPortUpdateAll()")
            .contains("public BulkProperties getBulkProperties()")
            .doesNotContain("ReactiveControllerSaveAll");
        assertThat(service).contains("ReactiveServiceUpdateAll<UUID, AccountEntity>")
            .contains("public BulkStrategy defaultBulkStrategy() { return BulkStrategy.ALL_OR_NOTHING; }")
            .doesNotContain("ReactiveServiceSaveAll");
    }

    @Test
    @DisplayName("Should serve the bulk patch route with the patch collaborators and implement its service mixin")
    void shouldServeTheBulkPatchWhenPatchAllIsRequested() {

        final String controller = controller(BulkOperation.PATCH_ALL);
        final String service = service(BulkOperation.PATCH_ALL);

        assertThat(controller).contains("ReactiveControllerPatchAll<UUID, AccountEntity, AccountEntity>")
            .contains("ReactiveInputPortPatchAll<UUID, AccountEntity> getReactiveInputPortPatchAll()")
            .contains("public PatchContentTypeNegotiator getPatchContentTypeNegotiator()")
            .contains("public BodyDeserializer getBodyDeserializer()")
            .contains("public BulkRequestParser getBulkRequestParser()")
            .contains("public ConversionService getConversionService()")
            .contains("public Class<UUID> getIdAdaptedType() { return UUID.class; }")
            .contains("this.bulkRequestParser = bulkRequestParser;");
        assertThat(service).contains("ReactiveServicePatchAll<UUID, AccountEntity>");
    }

    @Test
    @DisplayName("Should serve the bulk delete route and implement its service mixin")
    void shouldServeTheBulkDeleteWhenDeleteAllByIdIsRequested() {

        final String controller = controller(BulkOperation.DELETE_ALL_BY_ID);
        final String service = service(BulkOperation.DELETE_ALL_BY_ID);

        assertThat(controller).contains("ReactiveControllerDeleteAllById<UUID>")
            .contains("ReactiveInputPortDeleteAllById<UUID> getReactiveInputPortDeleteAllById()");
        assertThat(service).contains("ReactiveServiceDeleteAllById<UUID, AccountEntity>");
    }

    @Test
    @DisplayName("Should serve no patch collaborators when the entity asks for no bulk patch")
    void shouldServeNoPatchCollaboratorsWhenPatchAllIsNotRequested() {

        final String controller = controller(BulkOperation.UPDATE_ALL);

        assertThat(controller).doesNotContain("PatchAll").doesNotContain("getBodyDeserializer");
    }

    private static String controller(final BulkOperation operation) {

        return new ReactiveControllerClassGenerator(metadata(), ReactiveControllerFixtures.PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(false, false, false)).withBulk(bulk(operation))
            .generate()
            .toString()
            .replaceAll(WHITESPACE, " ");
    }

    private static String service(final BulkOperation operation) {

        return new ReactiveServiceClassGenerator(metadata(), ReactiveControllerFixtures.PROCESSOR_NAME, false, false,
            bulk(operation)).generate().toString().replaceAll(WHITESPACE, " ");
    }

    private static BulkConfig bulk(final BulkOperation operation) {

        return new BulkConfig(EnumSet.of(operation), BulkStrategy.ALL_OR_NOTHING, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);
    }

    private static EntityMetadata metadata() {

        return ReactiveControllerFixtures.metadata(DtoTypology.SAME, DtoContext.DEFAULT, RateLimitConfig.disabled());
    }
}
