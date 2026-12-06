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

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.OnTheFlyMode;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.WeaveOptions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AsyncControllerWeave}, verifying that an
 * {@code @Async}-selected single-entity write operation is emitted as a
 * {@code 202 Accepted} poll override on the generated controller while the
 * other write operations stay inherited.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AsyncControllerWeaveTest {

    /** The generated async-responder field declaration. */
    private static final String RESPONDER_FIELD = "AsyncOperationResponder asyncOperationResponder";

    /** The generated poll override body for the save handler. */
    private static final String SAVE_POLL_OVERRIDE
        = "asyncOperationResponder.poll(() -> getInputAdapterSave().saveModelFrom(";

    /** The generated fire-and-forget override body for the save handler. */
    private static final String SAVE_FIRE_AND_FORGET
        = "asyncOperationResponder.fireAndForget(() -> getInputAdapterSave().saveModelFrom(";

    private static String generate(final AsyncConfig async) {

        final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());
        final WeaveOptions options = new WeaveOptions(BulkConfig.disabled(), OnTheFlyMode.DISABLED, false,
            ApiSecurityConfig.disabled(), ApiInfoConfig.disabled(), async, ExportConfig.disabled());
        final JavaFile file
            = new ControllerClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME, false, false, false, options)
                .generate();
        return file.toString();
    }

    @Test
    void shouldEmitPollOverrideForAsyncSave() {

        // Arrange
        final AsyncConfig async = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE), AsyncMode.POLL);

        // Act
        final String code = generate(async);

        // Assert
        assertThat(code).contains(RESPONDER_FIELD);
        assertThat(code).contains(SAVE_POLL_OVERRIDE);
    }

    @Test
    void shouldEmitFireAndForgetOverrideWhenModeIsFireAndForget() {

        // Arrange
        final AsyncConfig async = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE), AsyncMode.FIRE_AND_FORGET);

        // Act
        final String code = generate(async);

        // Assert
        assertThat(code).contains(SAVE_FIRE_AND_FORGET);
    }

    @Test
    void shouldNotInjectResponderWhenNoOperationIsAsync() {

        // Act
        final String code = generate(AsyncConfig.disabled());

        // Assert
        assertThat(code).doesNotContain("asyncOperationResponder");
    }

    @Test
    void shouldOnlyWrapTheSelectedWriteOperation() {

        // Arrange — only SAVE is async; update must not be wrapped in the responder.
        final AsyncConfig async = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE), AsyncMode.POLL);

        // Act
        final String code = generate(async);

        // Assert — save is wrapped, update is not handed to the async responder.
        assertThat(code).contains(SAVE_POLL_OVERRIDE);
        assertThat(code).doesNotContain("getInputAdapterUpdateById().updateModelByIdFrom(");
    }
}
