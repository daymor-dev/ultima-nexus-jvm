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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the rows {@link RelationshipLinkAccessMethods} seeds through jOOQ for a generated link test.
 *
 * <p>
 * The seed writes the row's own columns straight into the table. A soft-deleting entity's table also carries a
 * {@code NOT NULL} flag column the row's columns do not include, so the seed has to create the row live or the insert
 * is refused by the database before the test starts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationshipLinkAccessMethodsTest {

    /** The store the probe rows are written into. */
    private static final FtStoreSeeding.Store JOOQ
        = new FtStoreSeeding.Store(FtStoreSeeding.Kind.JOOQ, "com.example.jooq", false);

    /** The accessor the seeded row's id is read through. */
    private static final String ACCESSOR = "linkTargetIdPath";

    /** The probe entity's simple name. */
    private static final String ENTITY = "Mast";

    /** The sample row of the probe entity. */
    private static final CodeBlock SAMPLE = CodeBlock.of("MastTestDataBuilder.aMast()");

    /** The insert of the probe row. */
    private static final String INSERT
        = "dsl.insertInto(com.example.jooq.Tables.MAST)" + ".set(dsl.newRecord(com.example.jooq.Tables.MAST, row))";

    @Test
    void shouldCreateTheSeededRowLiveWhenTheEntitySoftDeletes() {

        final MethodSpec seed = RelationshipLinkAccessMethods.seedRowMethod(ACCESSOR, JOOQ,
            new FtStoreSeeding.Row(SAMPLE, ENTITY, true, false, true));

        assertThat(seed.toString()).contains(INSERT + ".set(com.example.jooq.Tables.MAST.DELETED, false).execute();")
            .contains("return row.getId().toString();");
    }

    @Test
    void shouldWriteOnlyTheRowsOwnColumnsWhenTheEntityDoesNotSoftDelete() {

        final MethodSpec seed = RelationshipLinkAccessMethods.seedRowMethod(ACCESSOR, JOOQ,
            new FtStoreSeeding.Row(SAMPLE, ENTITY, false, false, true));

        assertThat(seed.toString()).contains(INSERT + ".execute();").doesNotContain("DELETED");
    }
}
