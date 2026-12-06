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

import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveServiceQueryWeave}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceQueryWeaveTest {

    /** Both query surfaces enabled. */
    private static final ReactiveServiceQueryWeave.Surfaces BOTH = new ReactiveServiceQueryWeave.Surfaces(true, true);

    @Test
    void shouldAddCountAndAggregateSurfacesWhenEntityIsUnowned() {

        final String code = woven(R2dbcAdapterFixtures.plainMetadata(), BOTH);

        assertThat(code).contains("ReactiveServiceCountFiltered<UUID>")
            .contains("ReactiveServiceAggregateFiltered<UUID>")
            .contains("getReactiveOutputPortAggregateFiltered()")
            .contains("return count(filter)");
    }

    @Test
    void shouldAddScopeTakingSurfacesWhenEntityIsOwned() {

        final String code = woven(R2dbcAdapterFixtures.ownedMetadata(), BOTH);

        assertThat(code).contains("ReactiveServiceCountOwned<UUID>")
            .contains("ReactiveServiceAggregateOwned<UUID>")
            .contains("getReactiveOutputPortAggregateOwned()")
            .contains("return count(scope, filter)");
    }

    @Test
    void shouldAddNothingWhenNoQuerySurfaceIsEnabled() {

        final String code
            = woven(R2dbcAdapterFixtures.plainMetadata(), new ReactiveServiceQueryWeave.Surfaces(false, false));

        assertThat(code).doesNotContain("Count").doesNotContain("Aggregate");
    }

    private static String woven(final EntityMetadata metadata, final ReactiveServiceQueryWeave.Surfaces surfaces) {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("AccountService");

        new ReactiveServiceQueryWeave(metadata, "outputPort", surfaces).addTo(builder);

        return JavaFile.builder(R2dbcAdapterFixtures.PACKAGE_NAME, builder.build()).build().toString();
    }
}
