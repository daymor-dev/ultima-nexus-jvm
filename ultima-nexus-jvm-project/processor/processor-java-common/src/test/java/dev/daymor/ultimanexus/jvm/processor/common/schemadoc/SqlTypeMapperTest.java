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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SqlTypeMapper} covering scalar, primitive,
 * temporal, collection, array, and fallback type mappings.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SqlTypeMapperTest {

    /** Portable SQL type for textual data. */
    private static final String VARCHAR = "varchar";

    /** Portable SQL type for 64-bit integers. */
    private static final String BIGINT = "bigint";

    /** The zone-aware timestamp type Hibernate's PostgreSQL dialect maps absolute instants to. */
    private static final String TIMESTAMPTZ = "timestamptz";

    @Test
    void shouldMapStringToVarchar() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(String.class))).isEqualTo(VARCHAR);
    }

    @Test
    void shouldMapUuidToUuid() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(UUID.class))).isEqualTo("uuid");
    }

    @Test
    void shouldMapBoxedLongToBigint() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(Long.class))).isEqualTo(BIGINT);
    }

    @Test
    void shouldMapPrimitiveLongToBigint() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.LONG)).isEqualTo(BIGINT);
    }

    @Test
    void shouldMapPrimitiveBooleanToBoolean() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.BOOLEAN)).isEqualTo("boolean");
    }

    @Test
    void shouldMapBigDecimalToNumeric() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(BigDecimal.class))).isEqualTo("numeric");
    }

    @Test
    void shouldMapInstantToTimestampWithZoneWhenMatchingHibernatePostgresDialect() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(Instant.class))).isEqualTo(TIMESTAMPTZ);
    }

    @Test
    void shouldMapZonedDateTimeToTimestampWithZone() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(ZonedDateTime.class))).isEqualTo(TIMESTAMPTZ);
    }

    @Test
    void shouldMapLocalDateTimeToTimestampWithoutZone() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(LocalDateTime.class))).isEqualTo("timestamp");
    }

    @Test
    void shouldMapOffsetTimeToTimeWithZone() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(OffsetTime.class))).isEqualTo("timetz");
    }

    @Test
    void shouldMapOffsetDateTimeToTimestampWithZone() {

        // Arrange, Act & Assert
        assertThat(SqlTypeMapper.toSqlType(TypeName.get(OffsetDateTime.class))).isEqualTo(TIMESTAMPTZ);
    }

    @Test
    void shouldRenderCollectionElementTypeAsArray() {

        // Arrange
        final TypeName listOfString = ParameterizedTypeName.get(ClassName.get(List.class), TypeName.get(String.class));

        // Act
        final String sql = SqlTypeMapper.toSqlType(listOfString);

        // Assert
        assertThat(sql).isEqualTo(VARCHAR + "[]");
    }

    @Test
    void shouldRenderByteArrayAsBytea() {

        // Arrange
        final TypeName byteArray = ArrayTypeName.of(TypeName.BYTE);

        // Act
        final String sql = SqlTypeMapper.toSqlType(byteArray);

        // Assert
        assertThat(sql).isEqualTo("bytea");
    }

    @Test
    void shouldFallBackToLowerCasedSimpleNameForUnknownReferenceType() {

        // Arrange
        final TypeName customEnum = ClassName.get("com.example", "CompanyStatus");

        // Act
        final String sql = SqlTypeMapper.toSqlType(customEnum);

        // Assert
        assertThat(sql).isEqualTo("companystatus");
    }

    @Test
    void shouldFallBackToVarcharForUnmappedJavaType() {

        // Arrange
        final TypeName stringBuilder = ClassName.get(StringBuilder.class);

        // Act
        final String sql = SqlTypeMapper.toSqlType(stringBuilder);

        // Assert
        assertThat(sql).isEqualTo(VARCHAR);
    }
}
