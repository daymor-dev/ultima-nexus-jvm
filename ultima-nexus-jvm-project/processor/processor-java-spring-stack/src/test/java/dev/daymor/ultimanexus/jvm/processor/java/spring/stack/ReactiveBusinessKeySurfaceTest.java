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

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveBusinessKeySurface}, the lookup by business key of a reactive entity.
 *
 * <p>
 * The cases decide that the surface follows the entity's declaration: it exists exactly when the entity declares a
 * business key, in the service and in the controller alike, that an owned entity reads through the scope-taking port,
 * and that a compound key is routed with one path segment per property.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveBusinessKeySurfaceTest {

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Matches the line wrapping JavaPoet applies to a long signature. */
    private static final String WHITESPACE = "\\s+";

    /** The business-key token every lookup type and member carries. */
    private static final String BUSINESS_KEY = "BusinessKey";

    /** The first key property. */
    private static final String REFERENCE = "reference";

    /** The type of every key property. */
    private static final ClassName STRING = ClassName.get(String.class);

    /** The one-property key. */
    private static final BusinessKeyField SINGLE
        = BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, STRING)));

    /** The compound key. */
    private static final BusinessKeyField COMPOUND = BusinessKeyField.of(
        List.of(new BusinessKeyField.Component(REFERENCE, STRING), new BusinessKeyField.Component("ownerId", STRING)));

    @Test
    void shouldRouteTheLookupFromTheControllerWhenTheKeyIsOneProperty() {

        final String code = controller(R2dbcAdapterFixtures.keyedMetadata(false, SINGLE));

        assertThat(code).as("GET /by-business-key/{value}")
            .contains("ReactiveControllerFindByBusinessKey<String, AccountEntity, AccountEntity>");
        assertThat(code).as("it delegates to the service")
            .contains(
                "ReactiveInputPortFindByBusinessKey<String, AccountEntity> getReactiveInputPortFindByBusinessKey(")
            .contains("Function<AccountEntity, AccountEntity> findByBusinessKeyResponseMapper(");
    }

    @Test
    void shouldRouteOneSegmentPerPropertyFromTheControllerWhenTheKeyIsCompound() {

        final String code = controller(R2dbcAdapterFixtures.keyedMetadata(false, COMPOUND));

        assertThat(code).contains("ReactiveControllerFindByBusinessKeyReply<Map<String, Object>, AccountEntity, ")
            .contains("@GetMapping(\"/by-business-key/{" + REFERENCE + "}/{ownerId}\")")
            .contains("return businessKeyReply(businessKey);")
            .doesNotContain("ReactiveControllerFindByBusinessKey<");
    }

    @Test
    void shouldReadThroughThePlainPortInTheServiceWhenNotOwned() {

        final String code = service(R2dbcAdapterFixtures.keyedMetadata(false, SINGLE));

        assertThat(code).contains("ReactiveServiceFindByBusinessKey<String, AccountEntity>")
            .contains("Class<AccountEntity> getModelClass(")
            .contains(
                "ReactiveOutputPortFindByBusinessKey<String, AccountEntity> getReactiveOutputPortFindByBusinessKey(")
            .doesNotContain("Owned<String");
    }

    @Test
    void shouldReadThroughTheScopeTakingPortInTheServiceWhenOwned() {

        final String code = service(R2dbcAdapterFixtures.keyedMetadata(true, SINGLE));

        assertThat(code).contains("ReactiveServiceFindByBusinessKeyOwned<String, AccountEntity>")
            .contains("ReactiveOutputPortFindByBusinessKeyOwned<String, AccountEntity> "
                + "getReactiveOutputPortFindByBusinessKeyOwned(");
    }

    @Test
    void shouldServeNothingWhenTheEntityDeclaresNoBusinessKey() {

        final EntityMetadata metadata = R2dbcAdapterFixtures.keyedMetadata(false, BusinessKeyField.NONE);

        assertThat(controller(metadata)).doesNotContain(BUSINESS_KEY);
        assertThat(service(metadata)).doesNotContain(BUSINESS_KEY);
    }

    private static String controller(final EntityMetadata metadata) {

        return new ReactiveControllerClassGenerator(metadata, PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate()
            .toString()
            .replaceAll(WHITESPACE, " ");
    }

    private static String service(final EntityMetadata metadata) {

        return new ReactiveServiceClassGenerator(metadata, PROCESSOR_NAME, true, false).generate()
            .toString()
            .replaceAll(WHITESPACE, " ");
    }
}
