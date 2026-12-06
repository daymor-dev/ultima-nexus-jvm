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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScopeReader;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the config resolvers reading a language-neutral declaration.
 *
 * <p>
 * Each case asserts both the absent-annotation default and a written
 * configuration, because the disabled default is what most entities actually
 * resolve to and a regression there is silent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NeutralConfigResolverTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The single state component the fake type declares. */
    private static final String CODE = "code";

    /** A representative export row ceiling. */
    private static final long MAX_ROWS = 500L;

    /** The history annotation's fully qualified name. */
    private static final String HISTORY_FQN = "dev.daymor.ultimanexus.jvm.annotation.History";

    /** The export annotation's fully qualified name. */
    private static final String EXPORT_FQN = "dev.daymor.ultimanexus.jvm.annotation.Export";

    /** The tenant-strategy attribute name. */
    private static final String STRATEGY_ATTR = "strategy";

    /** The async annotation's fully qualified name. */
    private static final String ASYNC_FQN = "dev.daymor.ultimanexus.jvm.annotation.Async";

    /** A representative span name. */
    private static final String SPAN_NAME = "voucher";

    /** A representative download base name. */
    private static final String FILE_NAME = "vouchers";

    /** A representative read operation. */
    private static final String FIND_ALL = "findAll";

    /** A representative write operation. */
    private static final String SAVE = "save";

    /** The {@code FIND_ALL} operation constant as written in source. */
    private static final String FIND_ALL_CONSTANT = "FIND_ALL";

    /** The {@code SAVE} operation constant as written in source. */
    private static final String SAVE_CONSTANT = "SAVE";

    private static FakeSourceType typeCarrying(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    @Test
    void shouldResolveTenantScopeNoneWhenAnnotationAbsent() {

        final TenantScope scope = TenantScopeReader.read(typeCarrying());

        assertThat(scope).isEqualTo(TenantScope.NONE);
    }

    @Test
    void shouldResolveTenantStrategyWhenAnnotationPresent() {

        final FakeSourceAnnotation scoped
            = FakeSourceAnnotation.of(TenantScopeReader.TENANT_SCOPED_FQN).with(STRATEGY_ATTR, "SCHEMA");

        final TenantScope scope = TenantScopeReader.read(typeCarrying(scoped));

        assertThat(scope.enabled()).isTrue();
        assertThat(scope.strategy()).isEqualTo(TenantStrategyKind.SCHEMA);
    }

    @Test
    void shouldDefaultTenantStrategyToRowLevelWhenUnset() {

        final FakeSourceAnnotation scoped = FakeSourceAnnotation.of(TenantScopeReader.TENANT_SCOPED_FQN);

        final TenantScope scope = TenantScopeReader.read(typeCarrying(scoped));

        assertThat(scope.strategy()).isEqualTo(TenantStrategyKind.ROW_LEVEL);
    }

    @Test
    void shouldResolveHistoryDisabledWhenAnnotationAbsent() {

        final HistoryConfig config = HistoryConfigResolver.resolve(typeCarrying());

        assertThat(config.enabled()).isFalse();
    }

    @Test
    void shouldDefaultHistoryToSnapshotAndExposedWhenAttributesUnset() {

        final FakeSourceAnnotation history = FakeSourceAnnotation.of(HISTORY_FQN);

        final HistoryConfig config = HistoryConfigResolver.resolve(typeCarrying(history));

        assertThat(config.enabled()).isTrue();
        assertThat(config.strategy()).isEqualTo(HistoryStrategy.SNAPSHOT);
        assertThat(config.exposed()).isTrue();
    }

    @Test
    void shouldReadHistoryExposedFalseWhenWritten() {

        final FakeSourceAnnotation history = FakeSourceAnnotation.of(HISTORY_FQN).with("exposed", false);

        final HistoryConfig config = HistoryConfigResolver.resolve(typeCarrying(history));

        assertThat(config.exposed()).isFalse();
    }

    @Test
    void shouldReadNoHistoryReadRolesWhenUnset() {

        final HistoryConfig config = HistoryConfigResolver.resolve(typeCarrying(FakeSourceAnnotation.of(HISTORY_FQN)));

        assertThat(config.readRoles()).isEmpty();
    }

    @Test
    void shouldReadHistoryReadRolesInOrderWhenWritten() {

        final List<String> roles = List.of("ADMIN", "AUDITOR");
        final FakeSourceAnnotation history = FakeSourceAnnotation.of(HISTORY_FQN).with("readRoles", roles);

        final HistoryConfig config = HistoryConfigResolver.resolve(typeCarrying(history));

        assertThat(config.readRoles()).containsExactlyElementsOf(roles);
    }

    @Test
    void shouldResolveObservedDisabledWhenAnnotationAbsent() {

        final ObservedConfig config = ObservedConfigResolver.resolve(typeCarrying());

        assertThat(config.enabled()).isFalse();
    }

    @Test
    void shouldReadObservedSpanNameAndOperationsInOrder() {

        final FakeSourceAnnotation observed = FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.Observed")
            .with("spanName", SPAN_NAME)
            .with("operations", List.of(FIND_ALL_CONSTANT, SAVE_CONSTANT));

        final ObservedConfig config = ObservedConfigResolver.resolve(typeCarrying(observed));

        assertThat(config.enabled()).isTrue();
        assertThat(config.spanName()).isEqualTo(SPAN_NAME);
        assertThat(config.operations()).containsExactly(FIND_ALL, SAVE);
    }

    @Test
    void shouldResolveAsyncDisabledWhenAnnotationAbsent() {

        final AsyncConfig config = AsyncConfigResolver.resolve(typeCarrying());

        assertThat(config.enabled()).isFalse();
    }

    @Test
    void shouldDefaultAsyncModeToPollWhenModeUnset() {

        final FakeSourceAnnotation async = FakeSourceAnnotation.of(ASYNC_FQN);

        final AsyncConfig config = AsyncConfigResolver.resolve(typeCarrying(async));

        assertThat(config.enabled()).isTrue();
        assertThat(config.mode()).isEqualTo(AsyncMode.POLL);
    }

    @Test
    void shouldReadAsyncOperationsAndModeWhenWritten() {

        final FakeSourceAnnotation async
            = FakeSourceAnnotation.of(ASYNC_FQN).with("value", List.of(SAVE_CONSTANT)).with("mode", "FIRE_AND_FORGET");

        final AsyncConfig config = AsyncConfigResolver.resolve(typeCarrying(async));

        assertThat(config.isAsync(AsyncOperation.SAVE)).isTrue();
        assertThat(config.mode()).isEqualTo(AsyncMode.FIRE_AND_FORGET);
    }

    @Test
    void shouldResolveExportDisabledWhenAnnotationAbsent() {

        final ExportConfig config = ExportConfigResolver.resolve(typeCarrying());

        assertThat(config.present()).isFalse();
    }

    @Test
    void shouldDefaultExportFormatToCsvWhenFormatsUnset() {

        final FakeSourceAnnotation export = FakeSourceAnnotation.of(EXPORT_FQN);

        final ExportConfig config = ExportConfigResolver.resolve(typeCarrying(export));

        assertThat(config.present()).isTrue();
        assertThat(config.formats()).containsExactly(ExportFormat.CSV);
        assertThat(config.maxRows()).isEqualTo(-1);
    }

    @Test
    void shouldReadExportFormatsFieldsAndCeilingWhenWritten() {

        final FakeSourceAnnotation export = FakeSourceAnnotation.of(EXPORT_FQN)
            .with("formats", List.of("EXCEL", "CSV"))
            .with("fields", List.of(CODE))
            .with("fileName", FILE_NAME)
            .with("maxRows", MAX_ROWS);

        final ExportConfig config = ExportConfigResolver.resolve(typeCarrying(export));

        assertThat(config.formats()).containsExactly(ExportFormat.EXCEL, ExportFormat.CSV);
        assertThat(config.fields()).containsExactly(CODE);
        assertThat(config.fileName()).isEqualTo(FILE_NAME);
        assertThat(config.maxRows()).isEqualTo(MAX_ROWS);
    }

    @Test
    void shouldFallBackToRowLevelWhenTenantStrategyUnrecognised() {

        // Arrange
        final FakeSourceAnnotation scoped
            = FakeSourceAnnotation.of(TenantScopeReader.TENANT_SCOPED_FQN).with(STRATEGY_ATTR, "BOGUS");

        // Act
        final TenantScope scope = TenantScopeReader.read(typeCarrying(scoped));

        // Assert
        assertThat(scope.strategy()).isEqualTo(TenantStrategyKind.ROW_LEVEL);
    }
}
