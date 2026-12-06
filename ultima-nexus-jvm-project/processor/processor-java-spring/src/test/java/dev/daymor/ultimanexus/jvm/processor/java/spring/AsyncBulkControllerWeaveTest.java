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
import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.OnTheFlyMode;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.WeaveOptions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AsyncBulkControllerWeave}, verifying that an
 * {@code @Async}-selected bulk write operation is emitted as a
 * {@code 202 Accepted} poll override wrapping the request-context-free
 * {@code *ModelsFrom} seam, while the other bulk handlers stay inherited.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AsyncBulkControllerWeaveTest {

    /** The generated poll override body for the save-all handler. */
    private static final String SAVE_ALL_POLL
        = "asyncOperationResponder.poll(() -> getInputAdapterSaveAll().saveAllModelsFrom(";

    /** The generated poll override body for the delete-all-by-id handler. */
    private static final String DELETE_ALL_BY_ID_POLL
        = "asyncOperationResponder.poll(() -> getInputAdapterDeleteAllById().deleteAllByIdModelsFrom(";

    private static BulkConfig bulk(final Set<BulkOperation> operations) {

        return new BulkConfig(operations, BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(), true, false);
    }

    private static String generate(final BulkConfig bulkConfig, final AsyncConfig async) {

        final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());
        final WeaveOptions options = new WeaveOptions(bulkConfig, OnTheFlyMode.DISABLED, false,
            ApiSecurityConfig.disabled(), ApiInfoConfig.disabled(), async, ExportConfig.disabled());
        final JavaFile file
            = new ControllerClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME, false, false, false, options)
                .generate();
        return file.toString();
    }

    @Test
    void shouldEmitPollOverrideForAsyncSaveAll() {

        // Arrange
        final BulkConfig bulkConfig = bulk(EnumSet.of(BulkOperation.SAVE_ALL));
        final AsyncConfig async = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE_ALL), AsyncMode.POLL);

        // Act
        final String code = generate(bulkConfig, async);

        // Assert
        assertThat(code).contains(SAVE_ALL_POLL);
    }

    @Test
    void shouldOnlyWrapTheSelectedBulkOperation() {

        // Arrange — both bulk ops are enabled, only SAVE_ALL is async.
        final BulkConfig bulkConfig = bulk(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID));
        final AsyncConfig async = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE_ALL), AsyncMode.POLL);

        // Act
        final String code = generate(bulkConfig, async);

        // Assert — save-all is wrapped, delete-all-by-id is not handed to the async responder.
        assertThat(code).contains(SAVE_ALL_POLL);
        assertThat(code).doesNotContain(DELETE_ALL_BY_ID_POLL);
    }

    @Test
    void shouldNotInjectResponderWhenNoBulkOperationIsAsync() {

        // Arrange — bulk ops enabled but async disabled.
        final BulkConfig bulkConfig = bulk(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID));

        // Act
        final String code = generate(bulkConfig, AsyncConfig.disabled());

        // Assert
        assertThat(code).doesNotContain(SAVE_ALL_POLL);
    }

    @Test
    void shouldValidateCreateEnvelopeWithCreateGroupsWhenSaveAllIsAsync() {

        // Arrange
        final BulkConfig bulkConfig = bulk(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID));
        final AsyncConfig async = new AsyncConfig(true,
            EnumSet.of(AsyncOperation.SAVE_ALL, AsyncOperation.DELETE_ALL_BY_ID), AsyncMode.POLL);

        // Act
        final String code = generate(bulkConfig, async).replaceAll("\\s+", " ");

        // Assert — the create envelope carries the create groups, the id envelope none.
        assertThat(code).contains("@Validated({Default.class, RequiredOnCreate.class}) @RequestBody final BulkRequest<")
            .contains("@RequestBody final BulkRequest<UUID> request");
        assertThat(code).doesNotContain("RequiredOnCreate.class}) @RequestBody final BulkRequest<UUID>");
    }
}
