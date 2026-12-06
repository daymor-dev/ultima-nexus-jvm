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
 * Unit tests for the {@code Idempotency-Key} of the generated multiplatform client's writes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpClientIdempotencyKeyTest {

    /** The example package literal. */
    private static final String EXAMPLE_PACKAGE = "com.example";

    /** The company literal. */
    private static final String COMPANY = "Company";

    /** The marker of the optional key parameter. */
    private static final String KEY_PARAMETER = "idempotencyKey: String? = null";

    /** The marker of every function declaration. */
    private static final String FUNCTION = "public suspend fun ";

    /** The headers argument a write carries for its key. */
    private static final String KEY_HEADERS = "headers = idempotencyKeyHeaders(idempotencyKey),";

    /** The name of the by-id update. */
    private static final String UPDATE_BY_ID = "updateById";

    /** The java util package. */
    private static final String JAVA_UTIL = "java.util";

    /** The uuid type name. */
    private static final String UUID_NAME = "UUID";

    @Test
    void shouldLetEveryWriteCarryAnOptionalKeyHeader() {

        final String source = generate(false);

        assertThat(source).contains("import dev.daymor.ultimanexus.kmp.client.idempotencyKeyHeaders")
            .contains(KEY_PARAMETER)
            .contains(KEY_HEADERS);

        for (final String write: List.of("save", UPDATE_BY_ID, "deleteById")) {

            assertThat(functionOf(source, write)).as("the %s write", write)
                .contains(KEY_PARAMETER)
                .contains(KEY_HEADERS);
        }
    }

    @Test
    void shouldNotOfferKeyOnAnyRead() {

        final String source = generate(false);

        for (final String read: List.of("findById", "findAll")) {

            assertThat(functionOf(source, read)).as("the %s read", read)
                .doesNotContain("idempotencyKey")
                .doesNotContain("headers =");
        }
    }

    @Test
    void shouldSendKeyBesideThePreconditionOfVersionedWrite() {

        final String update = functionOf(generate(true), UPDATE_BY_ID);

        assertThat(update).contains("headers = ifMatchHeaders(ifMatch) + idempotencyKeyHeaders(idempotencyKey),");
        assertThat(update.indexOf("ifMatch: String? = null")).as("the key follows the precondition")
            .isLessThan(update.indexOf(KEY_PARAMETER));
    }

    private static String functionOf(final String source, final String name) {

        final int start = source.indexOf(FUNCTION + name + "(");
        assertThat(start).as("the generated %s function", name).isNotNegative();
        final int next = source.indexOf(FUNCTION, start + 1);

        if (next < 0) {

            return source.substring(start);
        }
        return source.substring(start, next);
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
