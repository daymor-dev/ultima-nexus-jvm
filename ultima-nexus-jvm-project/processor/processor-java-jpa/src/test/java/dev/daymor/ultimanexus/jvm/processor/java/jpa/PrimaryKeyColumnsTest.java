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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PrimaryKeyColumns} covering the key columns of a
 * composite, a strongly-typed, a renamed, and a conventional id.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PrimaryKeyColumnsTest {

    /** The test package. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity simple name. */
    private static final String COUPON_NAME = "Coupon";

    /** The generated strongly-typed id wrapper. */
    private static final ClassName COUPON_ID_EMBEDDABLE = ClassName.get(PACKAGE_NAME, "CouponIdEmbeddable");

    /** Column the coupon's renamed identifier is stored in. */
    private static final String COUPON_KEY_COLUMN = "coupon_key";

    /** The first composite-key component. */
    private static final String TENANT_ID = "tenantId";

    /** The second composite-key component. */
    private static final String CONFIG_KEY = "configKey";

    /** The SQL type of a text key component. */
    private static final String VARCHAR = "varchar";

    /** The SQL type of a UUID key. */
    private static final String UUID_SQL = "uuid";

    @Test
    void shouldStoreStronglyTypedIdAsOneColumnOfItsWrappedValueType() {

        // Arrange
        final EntityJpaDetections detections = withKey(
            new EntityJpaDetections.CompositeKeyInfo(COUPON_ID_EMBEDDABLE, null, List.of("id"), List.of(),
                new EntityJpaDetections.StronglyTypedKey(
                    StronglyTypedIdDetector.Detection.explicit(ClassName.get(UUID.class)), IdStrategyConfig.DEFAULT)),
            IdStrategyConfig.DEFAULT);

        // Act
        final List<SpecialColumn> key = PrimaryKeyColumns.of(detections, coupon(COUPON_ID_EMBEDDABLE));

        // Assert
        assertThat(key).containsExactly(new SpecialColumn("id", UUID_SQL, false));
    }

    @Test
    void shouldStoreCompositeKeyAsOneColumnPerComponent() {

        // Arrange
        final EntityJpaDetections detections = withKey(
            new EntityJpaDetections.CompositeKeyInfo(ClassName.get(PACKAGE_NAME, "TenantConfigId"), null,
                List.of(TENANT_ID, CONFIG_KEY),
                List.of(new CompositeKeyClassGenerator.KeyComponent(TENANT_ID, ClassName.get(String.class)),
                    new CompositeKeyClassGenerator.KeyComponent(CONFIG_KEY, ClassName.get(String.class))),
                null),
            IdStrategyConfig.DEFAULT);

        // Act
        final List<SpecialColumn> key = PrimaryKeyColumns.of(detections, coupon(ClassName.get(UUID.class)));

        // Assert
        assertThat(key).containsExactly(new SpecialColumn("tenant_id", VARCHAR, false),
            new SpecialColumn("config_key", VARCHAR, false));
    }

    @Test
    void shouldRenameConventionalIdWhenIdDeclaresColumnName() {

        // Arrange
        final IdStrategyConfig renamed = new IdStrategyConfig(IdStrategyConfig.DEFAULT.strategy(),
            IdStrategyConfig.DEFAULT.sequence(), IdStrategyConfig.DEFAULT.allocationSize(), COUPON_KEY_COLUMN, false);
        final EntityJpaDetections detections = withKey(EntityJpaDetections.CompositeKeyInfo.NONE, renamed);

        // Act
        final List<SpecialColumn> key = PrimaryKeyColumns.of(detections, coupon(ClassName.get(UUID.class)));

        // Assert
        assertThat(key).containsExactly(new SpecialColumn(COUPON_KEY_COLUMN, UUID_SQL, false));
    }

    @Test
    void shouldKeepConventionalIdWhenNothingRenamesIt() {

        // Arrange
        final EntityJpaDetections detections
            = withKey(EntityJpaDetections.CompositeKeyInfo.NONE, IdStrategyConfig.DEFAULT);

        // Act
        final List<SpecialColumn> key = PrimaryKeyColumns.of(detections, coupon(ClassName.get(UUID.class)));

        // Assert
        assertThat(key).isEmpty();
    }

    private static
        EntityJpaDetections withKey(final EntityJpaDetections.CompositeKeyInfo key, final IdStrategyConfig idStrategy) {

        return new EntityJpaDetections(idStrategy, key, SchemaConfig.EMPTY, BusinessKeyConfig.EMPTY, Map.of(),
            Map.of());
    }

    private static EntityMetadata coupon(final TypeName idType) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, COUPON_NAME, ClassName.get(PACKAGE_NAME, COUPON_NAME),
                ClassName.get(PACKAGE_NAME, COUPON_NAME + "Entity"))
            .idTypeInfo(idType, idType)
            .api(CrudOperationSet.all(), "/coupons")
            .persistence("coupon", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .build();
    }
}
