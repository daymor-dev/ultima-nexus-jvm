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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Properties;

import org.jooq.SQLDialect;
import org.jooq.impl.DefaultDataType;
import org.jooq.impl.SQLDataType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests asserting that the GraalVM native-image configuration shipped
 * inside this module's jar keeps jOOQ startable under a closed world.
 *
 * <p>
 * The configuration is a resource rather than code, so nothing else in the
 * build would notice it being renamed, moved, or emptied. These tests also pin
 * the two upstream facts that make it necessary, so a jOOQ upgrade that removes
 * either one is reported here rather than in a native build nobody runs
 * per-commit.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqNativeImageMetadataTest {

    /** Location of the native-image configuration inside the packaged jar. */
    private static final String METADATA_PATH
        = "META-INF/native-image/dev.daymor.ultimanexus.jvm/jooq-persistence/native-image.properties";

    /**
     * The dialect data-type classes {@code SQLDataType.<clinit>} loads by name, read out of its
     * bytecode. They are present in the jar but referenced only reflectively, which is precisely
     * what makes them tree-shakeable under a closed world.
     */
    private static final List<String> DIALECT_TYPES = List.of("org.jooq.impl.SQLDataTypes$ClickHouseDataType",
        "org.jooq.impl.SQLDataTypes$DuckDBDataType", "org.jooq.impl.SQLDataTypes$TrinoDataType",
        "org.jooq.util.cubrid.CUBRIDDataType", "org.jooq.util.derby.DerbyDataType",
        "org.jooq.util.firebird.FirebirdDataType", "org.jooq.util.h2.H2DataType", "org.jooq.util.hsqldb.HSQLDBDataType",
        "org.jooq.util.ignite.IgniteDataType", "org.jooq.util.mariadb.MariaDBDataType",
        "org.jooq.util.mysql.MySQLDataType", "org.jooq.util.postgres.PostgresDataType",
        "org.jooq.util.sqlite.SQLiteDataType", "org.jooq.util.yugabytedb.YugabyteDBDataType");

    private static Properties nativeImageProperties() {

        try (InputStream stream = Thread.currentThread().getContextClassLoader().getResourceAsStream(METADATA_PATH)) {

            assertThat(stream).as("native-image configuration at %s", METADATA_PATH).isNotNull();
            final Properties properties = new Properties();
            properties.load(stream);
            return properties;
        } catch (final IOException e) {

            throw new UncheckedIOException(e);
        }
    }

    @Test
    void shouldInitializeJooqDuringTheBuildOfTheNativeImage() {

        assertThat(nativeImageProperties().getProperty("Args"))
            .as("jOOQ must be initialised at build time. The run-time policy is the opposite of the "
                + "fix: SQLDataType is already run-time-initialised, which is why its registry ends "
                + "up half-populated in an image")
            .isEqualTo("--initialize-at-build-time=org.jooq");
    }

    @Test
    void shouldLoadEveryDialectTypeReflectivelyRatherThanStatically() {

        assertThat(DIALECT_TYPES).allSatisfy(type -> assertThat(isLoadableByName(type))
            .as("%s must remain resolvable by name: SQLDataType.<clinit> loads all of them "
                + "reflectively inside a catch(Exception), so under a closed world each is "
                + "tree-shakeable and raises an Error the catch cannot handle. Should jOOQ start "
                + "referencing them statically, re-check whether the build-time initialisation "
                + "policy is still required.", type)
            .isTrue());
    }

    @Test
    void shouldResolveDialectQualifiedTypeFromThePopulatedRegistry() {

        assertThat(DefaultDataType.getDataType(SQLDialect.POSTGRES, SQLDataType.VARCHAR.getType()))
            .as("the per-dialect registry SQLDataType.<clinit> fills is what a native image must "
                + "snapshot complete; an unresolvable type here is the JVM-side shape of the "
                + "half-initialised registry that fails in an image")
            .isNotNull();
    }

    private static boolean isLoadableByName(final String type) {

        try {

            Class.forName(type, false, Thread.currentThread().getContextClassLoader());
            return true;
        } catch (final ClassNotFoundException e) {

            return false;
        }
    }
}
