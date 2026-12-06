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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

/**
 * The composite-key shape a test emitter needs to synthesise valid
 * identifiers for an {@code @EmbeddedId} entity.
 *
 * <p>
 * A composite-key entity (one carrying two or more {@code @CompositeKey}
 * record components) is mapped as a JPA {@code @EmbeddedId} whose type is
 * the generated {@code {Entity}Id} class. The test emitters cannot treat
 * its identity as a single {@code UUID}: the test-data builder must
 * populate the embedded id, the repository integration test must build a
 * non-existent composite id from its component constructor, and the
 * functional test must format the id as the
 * {@code component1:component2} path segment the generated
 * {@code Converter<String, {Entity}Id>} binds. This record carries the
 * ordered components (field name plus declared type) and the generated id
 * class so each emitter can build those values deterministically.
 * </p>
 *
 * {@snippet :
 * // For RegionSetting(@CompositeKey String country, @CompositeKey String region, String value):
 * // idType = RegionSettingId
 * // components = [Component("country", String), Component("region", String)]
 * }
 *
 * @param  idType     the generated composite-key class ({@code {Entity}Id}).
 * @param  components the ordered composite-key components.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record CompositeKeyTestInfo(ClassName idType, List<Component> components) {

    /**
     * Defensively copies the component list so the record stays
     * immutable.
     *
     * @param idType     the composite-key class name.
     * @param components the ordered composite-key components.
     */
    public CompositeKeyTestInfo {

        components = List.copyOf(components);
    }

    /**
     * A single composite-key component: its field name and declared
     * JavaPoet type.
     *
     * @param  fieldName the record-component field name.
     * @param  type      the component's declared type.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Component(String fieldName, TypeName type) {}
}
