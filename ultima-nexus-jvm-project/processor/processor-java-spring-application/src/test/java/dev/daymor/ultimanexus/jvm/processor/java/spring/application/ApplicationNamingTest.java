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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link ApplicationNaming}, pinning where a relationship to a
 * sibling application entity points.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationNamingTest {

    /** The package the application lives in. */
    private static final String PACKAGE = "com.example";

    /** The application type enclosing every entity. */
    private static final String APPLICATION = "Shop";

    /** The application-wide path prefix. */
    private static final String DEFAULT_PATH = "/api";

    /** The related entity's simple name. */
    private static final String CATEGORY_NAME = "Category";

    /** The relationship field. */
    private static final String FIELD = "category";

    /** The related sibling entity. */
    private static final ClassName CATEGORY = ClassName.get(PACKAGE, APPLICATION, CATEGORY_NAME);

    /** The owning sibling entity. */
    private static final ClassName PRODUCT = ClassName.get(PACKAGE, APPLICATION, "Product");

    @Test
    void shouldPointAtSiblingUnderApplicationPathWhenTargetDeclaresNone() {

        final SourceType owner = mock(SourceType.class);
        final SourceType target = mock(SourceType.class);
        final SourceEnvironment environment = mock(SourceEnvironment.class);
        given(owner.className()).willReturn(PRODUCT);
        given(environment.findType(CATEGORY.canonicalName())).willReturn(Optional.of(target));
        given(target.simpleName()).willReturn(CATEGORY.simpleName());

        final PropertyDescriptor resolved
            = ApplicationNaming.withSiblingTargetPath(categoryProperty(CATEGORY), owner, DEFAULT_PATH, environment);

        assertThat(resolved.relationship()).isNotNull()
            .extracting(RelationshipDescriptor::targetRestPath)
            .isEqualTo("/api/categories");
    }

    @Test
    void shouldKeepTargetPathWhenTargetIsNotSibling() {

        final SourceType owner = mock(SourceType.class);
        given(owner.className()).willReturn(PRODUCT);
        final PropertyDescriptor property = categoryProperty(ClassName.get(PACKAGE, CATEGORY_NAME));

        final PropertyDescriptor resolved
            = ApplicationNaming.withSiblingTargetPath(property, owner, DEFAULT_PATH, mock(SourceEnvironment.class));

        assertThat(resolved).isSameAs(property);
    }

    private static PropertyDescriptor categoryProperty(final ClassName target) {

        final ClassName entity = target.peerClass(target.simpleName() + "Entity");
        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE, entity, target, FIELD);
        return new PropertyDescriptor(FIELD, target, List.of(), false, false, false, relationship);
    }
}
