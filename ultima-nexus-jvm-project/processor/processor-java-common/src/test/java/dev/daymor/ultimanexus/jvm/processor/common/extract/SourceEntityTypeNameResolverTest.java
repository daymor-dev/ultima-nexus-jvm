/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of {@link SourceEntityTypeNameResolver#entityIsDomainModel}: an entity nested in a
 * {@code @GenerateApplication} declaration that names no DTO layer of its own is its own domain model, whichever
 * front end read the declaration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceEntityTypeNameResolverTest {

    /** The nested entity's name. */
    private static final String INNER = "test.shop.Shop.Product";

    /** The application annotation. */
    private static final String APPLICATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    /** The DTO annotation. */
    private static final String DTO = "dev.daymor.ultimanexus.jvm.annotation.GenerateDto";

    /** The stack trigger. */
    private static final String STACK = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    @Test
    void shouldTreatEntityAsItsOwnDomainModelWhenNestedInApplicationWithoutDtoLayer() {

        final FakeSourceType inner = declaration(INNER);
        application().withNestedType(inner);

        assertThat(SourceEntityTypeNameResolver.entityIsDomainModel(inner)).isTrue();
    }

    @Test
    void shouldKeepEntityAsDomainModelWhenNestedEntityNamesGenerateDto() {

        final FakeSourceType inner = declaration(INNER).withAnnotation(FakeSourceAnnotation.of(DTO));
        application().withNestedType(inner);

        assertThat(SourceEntityTypeNameResolver.entityIsDomainModel(inner)).isTrue();
    }

    @Test
    void shouldKeepEntityAsDomainModelWhenNestedEntityCarriesItsOwnStackTrigger() {

        final FakeSourceType inner = declaration(INNER).withAnnotation(FakeSourceAnnotation.of(STACK));
        application().withNestedType(inner);

        assertThat(SourceEntityTypeNameResolver.entityIsDomainModel(inner)).isTrue();
    }

    @Test
    void shouldKeepDtoLayerWhenEntityIsNotNestedInApplication() {

        assertThat(SourceEntityTypeNameResolver.entityIsDomainModel(declaration("test.shop.Product"))).isFalse();
    }

    private static FakeSourceType application() {

        return declaration("test.shop.Shop").withAnnotation(FakeSourceAnnotation.of(APPLICATION_FQN));
    }

    private static FakeSourceType declaration(final String name) {

        return FakeSourceType.of(name, SourceShape.RECORD, List.of(), List.of());
    }
}
