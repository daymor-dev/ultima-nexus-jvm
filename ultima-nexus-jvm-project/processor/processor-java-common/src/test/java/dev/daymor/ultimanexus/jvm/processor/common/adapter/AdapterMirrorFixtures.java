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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Builds language-neutral {@link SourceType} fixtures for adapter-plan reader
 * tests.
 *
 * <p>
 * These fixtures deliberately carry no compiler types. An earlier mocked-mirror
 * fixture rendered an enum attribute as its bare constant name, which a real
 * compiler does not do, so a reader could pass against the mock and misread the
 * same annotation in a real round.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AdapterMirrorFixtures {

    /** The {@code @ExposeMessaging} annotation FQN. */
    static final String EXPOSE_MESSAGING = "dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging";

    /** The {@code @ExposeReactiveRest} annotation FQN. */
    static final String EXPOSE_REACTIVE_REST = "dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest";

    /** The {@code @ExposeReactiveMessaging} annotation FQN. */
    static final String EXPOSE_REACTIVE_MESSAGING = "dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging";

    /** The {@code @ExposeCli} annotation FQN. */
    static final String EXPOSE_CLI = "dev.daymor.ultimanexus.jvm.annotation.ExposeCli";

    /** The {@code @ExposeStream} annotation FQN. */
    static final String EXPOSE_STREAM = "dev.daymor.ultimanexus.jvm.annotation.ExposeStream";

    /** The {@code @PersistR2dbc} annotation FQN. */
    static final String PERSIST_R2DBC = "dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc";

    /** The {@code @CallHttpReactive} annotation FQN. */
    static final String CALL_HTTP_REACTIVE = "dev.daymor.ultimanexus.jvm.annotation.CallHttpReactive";

    /** The {@code @CallHttp} annotation FQN. */
    private static final String CALL_HTTP = "dev.daymor.ultimanexus.jvm.annotation.CallHttp";

    /** The messaging {@code direction} attribute name. */
    private static final String DIRECTION_ATTR = "direction";

    /** The {@code operations} attribute name shared by the messaging and CLI mirrors. */
    private static final String OPERATIONS_ATTR = "operations";

    /** The qualified name every fixture type carries. */
    private static final String TYPE_FQN = "com.example.Fixture";

    private AdapterMirrorFixtures() {

        // Not instantiable
    }

    static SourceType typeWith(final String... annotationFqns) {

        final FakeSourceAnnotation[] annotations = new FakeSourceAnnotation[annotationFqns.length];

        for (int index = 0; index < annotationFqns.length; index++) {

            annotations[index] = mirror(annotationFqns[index]);
        }
        return typeOf(annotations);
    }

    static SourceType typeOf(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(TYPE_FQN, SourceShape.RECORD, List.of("id"), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    static FakeSourceAnnotation mirror(final String fqn) {

        return FakeSourceAnnotation.of(fqn);
    }

    static FakeSourceAnnotation messagingMirror(final String direction, final String... operations) {

        return withOperations(FakeSourceAnnotation.of(EXPOSE_MESSAGING).with(DIRECTION_ATTR, direction), operations);
    }

    static FakeSourceAnnotation callHttpMirror(final String service, final String path) {

        return httpMirror(CALL_HTTP, service, path);
    }

    static FakeSourceAnnotation callHttpReactiveMirror(final String service, final String path) {

        return httpMirror(CALL_HTTP_REACTIVE, service, path);
    }

    static FakeSourceAnnotation reactiveMessagingMirror(final String direction) {

        return FakeSourceAnnotation.of(EXPOSE_REACTIVE_MESSAGING).with(DIRECTION_ATTR, direction);
    }

    static FakeSourceAnnotation cliMirror(final String command, final String... operations) {

        return withOperations(FakeSourceAnnotation.of(EXPOSE_CLI).with("command", command), operations);
    }

    private static FakeSourceAnnotation httpMirror(final String fqn, final String service, final String path) {

        return FakeSourceAnnotation.of(fqn).with("service", service).with("path", path);
    }

    private static
        FakeSourceAnnotation withOperations(final FakeSourceAnnotation annotation, final String... operations) {

        if (operations.length > 0) {

            annotation.with(OPERATIONS_ATTR, List.of(operations));
        }
        return annotation;
    }
}
