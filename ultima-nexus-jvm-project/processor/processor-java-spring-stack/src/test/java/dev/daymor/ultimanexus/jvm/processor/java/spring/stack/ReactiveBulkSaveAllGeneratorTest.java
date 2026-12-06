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
 * Unit tests for the reactive bulk create the controller and service generators emit.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveBulkSaveAllGeneratorTest {

    /** The marker of every generated bulk type. */
    private static final String SAVE_ALL = "SaveAll";

    /** Matches the runs of whitespace the code printer inserts. */
    private static final String WHITESPACE = "\\s+";

    @Test
    @DisplayName("Should serve the bulk route with the reactive controller and its collaborators")
    void shouldServeTheBulkRouteWhenSaveAllIsRequested() {

        final String code = controller(bulk(BulkOperation.SAVE_ALL));

        assertThat(code).contains("ReactiveControllerSaveAll<UUID, AccountEntity, AccountEntity, AccountEntity>")
            .contains("ReactiveInputPortSaveAll<UUID, AccountEntity> getReactiveInputPortSaveAll()")
            .contains("public BulkProperties getBulkProperties()")
            .contains("public BulkPreferHeaderParser getBulkPreferHeaderParser()")
            .contains("public BulkSafetyValidator getBulkSafetyValidator()")
            .contains("public BulkResponseEncoder getBulkResponseEncoder()")
            .contains("this.bulkProperties = bulkProperties;")
            .contains("this.bulkResponseEncoder = bulkResponseEncoder;");
    }

    @Test
    @DisplayName("Should serve no bulk route when the entity asks for none")
    void shouldServeNoBulkRouteWhenBulkIsDisabled() {

        final String code = controller(BulkConfig.disabled());

        assertThat(code).doesNotContain(SAVE_ALL).doesNotContain("BulkProperties");
    }

    @Test
    @DisplayName("Should implement the bulk mixin in the service and carry the configured default strategy")
    void shouldImplementTheBulkMixinWhenSaveAllIsRequested() {

        final String code = new ReactiveServiceClassGenerator(metadata(), ReactiveControllerFixtures.PROCESSOR_NAME,
            false, false, bulk(BulkOperation.SAVE_ALL)).generate().toString().replaceAll(WHITESPACE, " ");

        assertThat(code).contains("ReactiveServiceSaveAll<UUID, AccountEntity>")
            .contains("public BulkStrategy defaultBulkStrategy() { return BulkStrategy.ALL_OR_NOTHING; }");
    }

    @Test
    @DisplayName("Should implement no bulk mixin in the service when the entity asks for none")
    void shouldImplementNoBulkMixinWhenBulkIsDisabled() {

        final String code
            = new ReactiveServiceClassGenerator(metadata(), ReactiveControllerFixtures.PROCESSOR_NAME, false, false)
                .generate()
                .toString();

        assertThat(code).doesNotContain(SAVE_ALL).doesNotContain("defaultBulkStrategy");
    }

    private static String controller(final BulkConfig bulk) {

        return new ReactiveControllerClassGenerator(metadata(), ReactiveControllerFixtures.PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(false, false, false)).withBulk(bulk)
            .generate()
            .toString()
            .replaceAll(WHITESPACE, " ");
    }

    private static BulkConfig bulk(final BulkOperation operation) {

        return new BulkConfig(EnumSet.of(operation), BulkStrategy.ALL_OR_NOTHING, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);
    }

    private static EntityMetadata metadata() {

        return ReactiveControllerFixtures.metadata(DtoTypology.SAME, DtoContext.DEFAULT, RateLimitConfig.disabled());
    }
}
