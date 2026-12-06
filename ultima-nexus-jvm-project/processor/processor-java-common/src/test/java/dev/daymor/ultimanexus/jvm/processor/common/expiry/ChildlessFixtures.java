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

package dev.daymor.ultimanexus.jvm.processor.common.expiry;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * Builders shared by the {@code @PurgeChildless} reading tests: a parent, its annotation, a child that points at it
 * and the environment that finds the child.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ChildlessFixtures {

    /** The parent entity of the fixtures. */
    static final String PARENT_NAME = "SignInSession";

    /** The qualified name of the parent. */
    static final String PARENT_FQN = "com.example.SignInSession";

    /** The table of the parent. */
    static final String PARENT_TABLE = "sign_in_session";

    /** The qualified name of the child. */
    static final String CHILD_FQN = "com.example.RefreshToken";

    /** The creation field of the parent. */
    static final String CREATED = "createdAt";

    /** The child property pointing at the parent. */
    static final String VIA = "session";

    /** The attribute carrying the children. */
    static final String CHILDREN_ATTR = "children";

    /** The attribute carrying the grace. */
    static final String AFTER_ATTR = "after";

    /** The {@code @GenerateStack} annotation name. */
    static final String GENERATE_STACK = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The {@code @Relationship} annotation name. */
    static final String RELATIONSHIP = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The {@code @PurgeChildless.Child} annotation name. */
    private static final String CHILD_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.PurgeChildless$Child";

    /** The type of every key. */
    private static final String KEY_TYPE = "java.util.UUID";

    private ChildlessFixtures() {

        // Not instantiable
    }

    static FakeSourceAnnotation child(final String type, final String via) {

        return FakeSourceAnnotation.of(CHILD_ANNOTATION).with("type", type).with("via", via);
    }

    static FakeSourceAnnotation purge() {

        return FakeSourceAnnotation.of(ChildlessConfigReader.PURGE_CHILDLESS_FQN)
            .with(ExpiryFixtures.FIELD_ATTR, CREATED)
            .with(CHILDREN_ATTR, List.of(child(CHILD_FQN, VIA)));
    }

    static FakeSourceType parent(final FakeSourceAnnotation purge, final FakeSourceProperty... fields) {

        final List<FakeSourceProperty> properties = new ArrayList<>();

        properties.add(FakeSourceProperty.of("id", KEY_TYPE));
        properties.addAll(List.of(fields));
        return FakeSourceType.withProperties(PARENT_FQN, SourceShape.RECORD, properties, List.of())
            .withAnnotation(purge);
    }

    static FakeSourceType validParent(final FakeSourceAnnotation purge) {

        return parent(purge, ExpiryFixtures.indexedField(CREATED, ExpiryFixtures.INSTANT));
    }

    static FakeSourceType childEntity(final FakeSourceProperty reference) {

        return childEntity(CHILD_FQN, reference);
    }

    static FakeSourceType childEntity(final String qualifiedName, final FakeSourceProperty reference) {

        return childEntity(qualifiedName, reference, FakeSourceAnnotation.of(GENERATE_STACK));
    }

    static FakeSourceType childEntity(
        final String qualifiedName, final FakeSourceProperty reference, final FakeSourceAnnotation generateStack) {

        return FakeSourceType
            .withProperties(qualifiedName, SourceShape.RECORD,
                List.of(FakeSourceProperty.of("id", KEY_TYPE), reference), List.of())
            .withAnnotation(generateStack);
    }

    static FakeSourceProperty pointingAtParent() {

        return FakeSourceProperty.of(VIA, PARENT_FQN);
    }

    static FakeSourceEnvironment environmentWith(final FakeSourceType... types) {

        final FakeSourceEnvironment.Builder builder = FakeSourceEnvironment.builder();

        for (final FakeSourceType type: types) {

            builder.withType(type);
        }
        return builder.build();
    }

    static Optional<ChildlessConfig> read(final FakeSourceType parent, final FakeSourceEnvironment environment) {

        return ChildlessConfigReader.read(parent, PARENT_NAME, PARENT_TABLE, ExpiryFixtures.relational(), environment);
    }
}
