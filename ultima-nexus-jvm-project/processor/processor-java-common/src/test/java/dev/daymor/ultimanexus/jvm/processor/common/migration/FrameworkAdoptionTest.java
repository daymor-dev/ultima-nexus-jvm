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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorIndexType;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorMetric;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSchema;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the adoption path for an application that copied the pgvector script into a migration of its own: Flyway
 * records the checksum of the copy, and the generated script of the same version and description has the same one;
 * the tenant column the store added later follows as a script of its own.
 *
 * <p>
 * Flyway's checksum is a CRC-32 over the UTF-8 bytes of each line of the script, line endings excluded and a
 * leading byte-order mark dropped; the test computes exactly that.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkAdoptionTest {

    /** The migration an application kept in its repository, copied from {@code PgVectorSchema.script}. */
    private static final String HAND_COPY = "CREATE EXTENSION IF NOT EXISTS vector;\n"
        + "CREATE TABLE IF NOT EXISTS embedding_store (id text NOT NULL, model text NOT NULL, content text NOT NULL, "
        + "metadata jsonb NOT NULL DEFAULT '{}'::jsonb, embedding vector(768) NOT NULL, PRIMARY KEY (model, id));\n"
        + "CREATE INDEX IF NOT EXISTS embedding_store_embedding_idx ON embedding_store USING hnsw (embedding "
        + "vector_cosine_ops);\n";

    private static int flywayChecksum(final String script) throws IOException {

        final CRC32 crc = new CRC32();

        try (BufferedReader reader = new BufferedReader(new StringReader(script))) {

            boolean first = true;
            String line = reader.readLine();

            while (line != null) {

                if (first && line.startsWith("﻿")) {

                    line = line.substring(1);
                }
                first = false;
                crc.update(line.getBytes(StandardCharsets.UTF_8));
                line = reader.readLine();
            }
        }
        return (int) crc.getValue();
    }

    private static String generated() {

        return FrameworkTables.select(
            Map.of(FrameworkTables.OPTION, FrameworkTables.PGVECTOR, FrameworkTables.PGVECTOR_DIMENSION_OPTION, "768"),
            name -> false).scripts().getFirst().sql();
    }

    @Test
    void shouldGiveTheStoresScriptTheTextOfTheGeneratedScriptFollowedByItsTenantColumn() {

        final PgVectorSettings settings
            = new PgVectorSettings("embedding_store", 768, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, "model");
        final List<FrameworkScript> scripts
            = FrameworkTables
                .select(Map.of(FrameworkTables.OPTION, FrameworkTables.PGVECTOR,
                    FrameworkTables.PGVECTOR_DIMENSION_OPTION, "768"), name -> false)
                .scripts();

        assertThat(PgVectorSchema.script(settings)).startsWith(generated())
            .isEqualTo(scripts.getFirst().sql() + scripts.getLast().sql());
    }

    @Test
    void shouldGiveTheGeneratedPgvectorScriptTheChecksumOfMigrationKeptInTheRepository() throws IOException {

        assertThat(flywayChecksum(generated())).isEqualTo(flywayChecksum(HAND_COPY));
    }

    @Test
    void shouldIgnoreLineEndingsAndTheByteOrderMarkLikeFlyway() throws IOException {

        assertThat(flywayChecksum("﻿" + HAND_COPY.replace("\n", "\r\n"))).isEqualTo(flywayChecksum(generated()));
    }

    @Test
    void shouldGiveCopyWithDifferentLayoutOtherChecksum() throws IOException {

        assertThat(flywayChecksum(HAND_COPY.replace("(model, id)", "(model,id)")))
            .isNotEqualTo(flywayChecksum(generated()));
    }
}
