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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RestPathResolver}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestPathResolverTest {

    /** The framework annotation package. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The stack trigger. */
    private static final String STACK = ANNOTATION_PACKAGE + ".GenerateStack";

    /** A bundle carrying the trigger. */
    private static final String CRUD_API = ANNOTATION_PACKAGE + ".CrudApi";

    /** A bundle carrying the trigger through another bundle. */
    private static final String SECURED_CRUD_API = ANNOTATION_PACKAGE + ".SecuredCrudApi";

    /** The REST transport marker, declaring the path as its value. */
    private static final String EXPOSE_REST = ANNOTATION_PACKAGE + ".ExposeRest";

    /** The path {@code @ExposeRest} declares. */
    private static final String EXPOSED_PATH = "/wares";

    /** The member declaring the path. */
    private static final String PATH = "path";

    /** The probe's simple name. */
    private static final String SIMPLE_NAME = "Product";

    /** The path the trigger declares. */
    private static final String TRIGGER_PATH = "/goods";

    /** The path a bundle declares. */
    private static final String BUNDLE_PATH = "/catalogue";

    @Test
    void shouldDeriveThePathWhenNoneIsDeclared() {

        assertThat(RestPathResolver.resolve(product(), SIMPLE_NAME)).isEqualTo("/products");
    }

    @Test
    void shouldHonourThePathDeclaredOnTheBundle() {

        final FakeSourceType type = product().withAnnotation(crudApi().with(PATH, BUNDLE_PATH));

        assertThat(RestPathResolver.resolve(type, SIMPLE_NAME)).isEqualTo(BUNDLE_PATH);
    }

    @Test
    void shouldHonourThePathDeclaredOnNestedBundle() {

        final FakeSourceAnnotation secured
            = FakeSourceAnnotation.of(SECURED_CRUD_API).with(PATH, BUNDLE_PATH).withMeta(crudApi());

        assertThat(RestPathResolver.resolve(product().withAnnotation(secured), SIMPLE_NAME)).isEqualTo(BUNDLE_PATH);
    }

    @Test
    void shouldPreferThePathDeclaredOnTheTrigger() {

        final FakeSourceType type = product().withAnnotation(crudApi().with(PATH, BUNDLE_PATH))
            .withAnnotation(FakeSourceAnnotation.of(STACK).with(PATH, TRIGGER_PATH));

        assertThat(RestPathResolver.resolve(type, SIMPLE_NAME)).isEqualTo(TRIGGER_PATH);
    }

    @Test
    void shouldFallBackToTheBundleWhenTheTriggerLeavesThePathEmpty() {

        final FakeSourceType type = product().withAnnotation(crudApi().with(PATH, BUNDLE_PATH))
            .withAnnotation(FakeSourceAnnotation.of(STACK).with(PATH, ""));

        assertThat(RestPathResolver.declared(type)).contains(BUNDLE_PATH);
    }

    @Test
    void shouldHonourThePathDeclaredOnExposeRest() {

        final FakeSourceType type
            = product().withAnnotation(crudApi().with(PATH, BUNDLE_PATH)).withAnnotation(exposeRest());

        assertThat(RestPathResolver.resolve(type, SIMPLE_NAME)).isEqualTo(EXPOSED_PATH);
    }

    @Test
    void shouldPreferTheTriggerOverExposeRest() {

        final FakeSourceAnnotation trigger = FakeSourceAnnotation.of(STACK).with(PATH, TRIGGER_PATH);
        final FakeSourceType type = product().withAnnotation(exposeRest()).withAnnotation(trigger);

        assertThat(RestPathResolver.declared(type)).contains(TRIGGER_PATH);
    }

    private static FakeSourceAnnotation exposeRest() {

        return FakeSourceAnnotation.of(EXPOSE_REST).with("value", EXPOSED_PATH);
    }

    private static FakeSourceType product() {

        return FakeSourceType.of("com.example.Product", SourceShape.RECORD, List.of(), List.of());
    }

    private static FakeSourceAnnotation crudApi() {

        return FakeSourceAnnotation.of(CRUD_API).withMeta(FakeSourceAnnotation.of(STACK));
    }
}
