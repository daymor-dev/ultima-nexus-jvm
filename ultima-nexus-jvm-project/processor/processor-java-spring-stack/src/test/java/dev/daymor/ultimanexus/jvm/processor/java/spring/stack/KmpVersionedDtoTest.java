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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the Kotlin response model of a versioned entity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpVersionedDtoTest {

    /** A name used by the fixture. */
    private static final String COMPANY = "Company";

    /** A name used by the fixture. */
    private static final String JAVA_UTIL = "java.util";

    /** A name used by the fixture. */
    private static final String UUID_NAME = "UUID";

    /** A name used by the fixture. */
    private static final String NAME = "name";

    /** The package of the fixture entity. */
    private static final String PACKAGE = "com.example";

    /** The declaration of the version component. */
    private static final String VERSION_COMPONENT = "val version: Long? = null,";

    @Test
    void shouldCarryTheVersionOnTheResponseOfVersionedEntities() {

        assertThat(generate(true)).as("without it a pulled row has nothing to send back as If-Match")
            .contains(VERSION_COMPONENT);
    }

    @Test
    void shouldCarryNoVersionForAnEntityThatIsNotVersioned() {

        assertThat(generate(false)).doesNotContain("val version");
    }

    private static String generate(final boolean versioned) {

        final EntityMetadata metadata
            = EntityMetadata.builder()
                .naming(PACKAGE, COMPANY, ClassName.get(PACKAGE, COMPANY), ClassName.get(PACKAGE, "CompanyEntity"))
                .idTypeInfo(ClassName.get(JAVA_UTIL, UUID_NAME), ClassName.get(JAVA_UTIL, UUID_NAME))
                .propertyCatalog(List.of(
                    new PropertyDescriptor(NAME, ClassName.get(String.class), List.of(), false, false, false, null)),
                    List.of())
                .api(CrudOperationSet.all(), "companies")
                .persistence("company", SourceKind.RECORD, PersistenceFlags.of(versioned, false, false),
                    new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
                .build();
        final DtoMembership membership = new DtoMembership(Map.of("id", Set.of(DtoTarget.RESPONSE), NAME,
            Set.of(DtoTarget.RESPONSE, DtoTarget.REQUEST, DtoTarget.PATCH_REQUEST)));

        return new KmpDtoGenerator(metadata, membership).generate();
    }
}
