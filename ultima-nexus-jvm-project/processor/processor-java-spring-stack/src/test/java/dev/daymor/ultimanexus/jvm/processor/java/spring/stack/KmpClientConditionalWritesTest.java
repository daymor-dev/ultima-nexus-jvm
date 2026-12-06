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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the conditional writes of the generated multiplatform client.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpClientConditionalWritesTest {

    /** The example package literal. */
    private static final String EXAMPLE_PACKAGE = "com.example";

    /** The company literal. */
    private static final String COMPANY = "Company";

    /** The java util literal. */
    private static final String JAVA_UTIL = "java.util";

    /** The uuid name literal. */
    private static final String UUID_NAME = "UUID";

    /** The marker of the optional precondition parameter. */
    private static final String IF_MATCH_PARAMETER = "ifMatch: String? = null";

    /** The update, patch and delete of the by-id surface. */
    private static final int CONDITIONAL_WRITES = 3;

    @Test
    void shouldLetVersionedByIdWritesCarryAnIfMatch() {

        final String source = generate(true);

        assertThat(source).as("the optional precondition, so a caller that tracks no version is unchanged")
            .contains("import dev.daymor.ultimanexus.kmp.client.ifMatchHeaders")
            .contains(IF_MATCH_PARAMETER)
            .contains("headers = ifMatchHeaders(ifMatch) + idempotencyKeyHeaders(idempotencyKey),");
        assertThat(source.split("ifMatch: String\\? = null", -1)).as("update, patch and delete, and no other call")
            .hasSize(CONDITIONAL_WRITES + 1);
    }

    @Test
    void shouldNotOfferAnIfMatchWhenTheEntityIsNotVersioned() {

        assertThat(generate(false)).as("the server ignores a precondition it cannot evaluate")
            .doesNotContain("ifMatch")
            .doesNotContain("ifMatchHeaders");
    }

    private static String generate(final boolean versioned) {

        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(EXAMPLE_PACKAGE, COMPANY, ClassName.get(EXAMPLE_PACKAGE, COMPANY),
                ClassName.get(EXAMPLE_PACKAGE, "CompanyEntity"))
            .idTypeInfo(ClassName.get(JAVA_UTIL, UUID_NAME), ClassName.get(JAVA_UTIL, UUID_NAME))
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.of(versioned, false, false),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .build();

        return new KmpClientGenerator(metadata, "companies", "", QueryConfig.disabled(), ProjectionConfig.disabled(),
            ClientCapabilities.none()).generate();
    }
}
