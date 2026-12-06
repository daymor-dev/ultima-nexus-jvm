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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TypeHierarchy} verifying the standalone
 * constant and the {@link TypeHierarchy#hasParent()} helper.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TypeHierarchyTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    @Test
    void shouldExposeNoBaseTypeAndNoParentWhenNone() {

        final TypeHierarchy hierarchy = TypeHierarchy.NONE;

        assertThat(hierarchy.baseTypeInfo()).isEqualTo(BaseTypeInfo.NONE);
        assertThat(hierarchy.parent()).isNull();
        assertThat(hierarchy.hasParent()).isFalse();
    }

    @Test
    void shouldReportHasParentWhenParentSet() {

        final ParentLink parent
            = new ParentLink(ClassName.get(PACKAGE_NAME, "ParentEntity"), "SINGLE_TABLE", List.of());

        final TypeHierarchy hierarchy = new TypeHierarchy(BaseTypeInfo.NONE, parent);

        assertThat(hierarchy.hasParent()).isTrue();
        assertThat(hierarchy.parent()).isSameAs(parent);
    }

    @Test
    void shouldRetainBaseTypeInfoWhenSet() {

        final BaseTypeInfo base = new BaseTypeInfo(ClassName.get(PACKAGE_NAME, "Auditable"), true, List.of());

        final TypeHierarchy hierarchy = new TypeHierarchy(base, null);

        assertThat(hierarchy.baseTypeInfo()).isSameAs(base);
        assertThat(hierarchy.hasParent()).isFalse();
    }
}
