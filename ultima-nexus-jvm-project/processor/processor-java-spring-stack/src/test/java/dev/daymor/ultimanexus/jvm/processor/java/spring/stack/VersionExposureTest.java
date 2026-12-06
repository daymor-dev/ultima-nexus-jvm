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
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VersionExposure}: which records publish a versioned entity's version.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VersionExposureTest {

    /** The component naming the row. */
    private static final String NAME_COMPONENT = "name";

    /** The component carrying the version. */
    private static final String VERSION = "version";

    private static PropertyDescriptor name() {

        return new PropertyDescriptor(NAME_COMPONENT, ClassName.get(String.class), List.of(), false, false, false,
            null);
    }

    @Test
    void shouldAppendNullableLongVersionsToTheRecordsThatPublishThem() {

        final DtoMembership membership
            = new DtoMembership(Map.of(VERSION, Set.of(DtoTarget.RESPONSE, DtoTarget.SINGLE)));

        final List<PropertyDescriptor> response
            = VersionExposure.withVersion(List.of(name()), membership, DtoTarget.RESPONSE);

        assertThat(response).extracting(PropertyDescriptor::fieldName).containsExactly(NAME_COMPONENT, VERSION);
        assertThat(response.get(1).type()).isEqualTo(TypeName.get(Long.class));
    }

    @Test
    void shouldLeaveRequestsWithoutVersionsBecauseTheClientNamesItInIfMatch() {

        final DtoMembership membership
            = new DtoMembership(Map.of(VERSION, Set.of(DtoTarget.RESPONSE, DtoTarget.SINGLE)));

        assertThat(VersionExposure.withVersion(List.of(name()), membership, DtoTarget.REQUEST))
            .extracting(PropertyDescriptor::fieldName)
            .containsExactly(NAME_COMPONENT);
    }

    @Test
    void shouldNotAddSecondVersionsToRecordsThatDeclareOne() {

        final PropertyDescriptor declared
            = new PropertyDescriptor(VERSION, ClassName.get(Long.class), List.of(), false, false, false, null);
        final DtoMembership membership = new DtoMembership(Map.of(VERSION, Set.of(DtoTarget.RESPONSE)));

        assertThat(VersionExposure.withVersion(List.of(declared), membership, DtoTarget.RESPONSE)).hasSize(1);
    }
}
