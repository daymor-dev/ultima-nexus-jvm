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

package dev.daymor.ultimanexus.jvm.processor.common.privacy;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceTypeRef;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Builds the language-neutral declarations the privacy graph scanner tests run
 * against.
 *
 * <p>
 * The scanner reads only the neutral contract, so its tests need no compiler
 * elements at all; the element-based doubles live in
 * {@link PrivacyElementMocks} and are used solely by the tests that exercise
 * the Java front end's wrapper.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PrivacyFakes {

    /** The package the neutral fakes are declared in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The {@code @PersonalData} annotation FQN. */
    private static final String PERSONAL_DATA_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersonalData";

    /** The {@code subject} attribute name. */
    private static final String SUBJECT_ATTR = "subject";

    /** The {@code @SubjectId} annotation FQN. */
    private static final String SUBJECT_ID_FQN = "dev.daymor.ultimanexus.jvm.annotation.SubjectId";

    /** The JDK set type a collection property is modelled with. */
    private static final String SET_FQN = "java.util.Set";

    private PrivacyFakes() {

        // Not instantiable
    }

    /**
     * Creates a neutral record type carrying the supplied properties.
     *
     * @param  simpleName the record's simple name.
     * @param  properties its properties.
     * @return            the fake type.
     */
    static FakeSourceType record(final String simpleName, final SourceProperty... properties) {

        return FakeSourceType.withProperties(PACKAGE_NAME + '.' + simpleName, SourceShape.RECORD, List.of(properties),
            List.of());
    }

    /**
     * Creates a neutral record type annotated {@code @PersonalData(subject = true)}.
     *
     * @param  simpleName the record's simple name.
     * @param  properties its properties.
     * @return            the fake type.
     */
    static FakeSourceType subject(final String simpleName, final SourceProperty... properties) {

        return record(simpleName, properties)
            .withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA_FQN).with(SUBJECT_ATTR, Boolean.TRUE));
    }

    /**
     * Creates a property carrying no privacy annotation.
     *
     * @param  name the property name.
     * @return      the fake property.
     */
    static FakeSourceProperty plain(final String name) {

        return FakeSourceProperty.of(name, "java.lang.String");
    }

    /**
     * Creates a property annotated with a bare {@code @PersonalData}.
     *
     * @param  name the property name.
     * @return      the fake property.
     */
    static FakeSourceProperty personal(final String name) {

        return plain(name).withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA_FQN));
    }

    /**
     * Creates a property holding the subject's identifier as a plain value, marked {@code @SubjectId}.
     *
     * @param  name the property name.
     * @return      the fake property.
     */
    static FakeSourceProperty subjectId(final String name) {

        return FakeSourceProperty.of(name, "java.util.UUID").withAnnotation(FakeSourceAnnotation.of(SUBJECT_ID_FQN));
    }

    /**
     * Creates a property whose type references another entity.
     *
     * @param  name   the property name.
     * @param  target the referenced entity.
     * @return        the fake property.
     */
    static FakeSourceProperty reference(final String name, final SourceType target) {

        return FakeSourceProperty.of(name, target.qualifiedName())
            .ofType(new FakeSourceTypeRef(target.qualifiedName()).resolvingTo(target));
    }

    /**
     * Creates a property holding a collection of another entity.
     *
     * @param  name   the property name.
     * @param  target the referenced entity.
     * @return        the fake property.
     */
    static FakeSourceProperty collection(final String name, final SourceType target) {

        return FakeSourceProperty.of(name, SET_FQN)
            .ofType(new FakeSourceTypeRef(SET_FQN)
                .withTypeArguments(List.of(new FakeSourceTypeRef(target.qualifiedName()).resolvingTo(target))));
    }

    /**
     * Returns a mutable list holding the supplied elements, for tests that
     * build an entity universe incrementally.
     *
     * @param  entities the entities to collect.
     * @return          the mutable list.
     */
    static List<SourceType> universe(final SourceType... entities) {

        return new ArrayList<>(List.of(entities));
    }
}
