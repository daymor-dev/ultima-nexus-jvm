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

import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BatchAccessMethods} and the batch gates of
 * {@link FtMixinGates}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BatchAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Pallet";

    /** The generated FT's simple name. */
    private static final String FT_NAME = "PalletFT";

    /** The drained Kafka topic. */
    private static final String TOPIC = "pallets";

    /** The load-job path hook. */
    private static final String LOAD_PATH_HOOK = "getLoadJobPath";

    /** The drain-job path hook. */
    private static final String DRAIN_PATH_HOOK = "getDrainJobPath";

    /** The custom-job path hook. */
    private static final String CUSTOM_PATH_HOOK = "getCustomJobPath";

    /** The stored-count path hook. */
    private static final String COUNT_PATH_HOOK = "getStoredCountPath";

    /** The drain publisher hook. */
    private static final String PUBLISH_HOOK = "publishDrainMessage";

    /** A sample chunk size. */
    private static final int CHUNK = 100;

    @Test
    void shouldEmitLoadJobPathAndCountPathWhenEntityDeclaresLoad() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        final BatchConfig batch = batch(load());

        BatchAccessMethods.addAll(test, metadata(), flags(true), batch);

        assertThat(test.methodSpecs).extracting(method -> method.name).containsExactly(LOAD_PATH_HOOK, COUNT_PATH_HOOK);
        assertThat(returnedLiteral(test, LOAD_PATH_HOOK)).isEqualTo("\"palletload\"");
        assertThat(returnedLiteral(test, COUNT_PATH_HOOK)).isEqualTo("\"$.totalElementsOrNull\"");
        assertThat(FtMixinGates.batchLoadApplies(metadata(), flags(true), batch)).isTrue();
    }

    @Test
    void shouldPublishToDrainedTopicWhenEntityDeclaresKafkaDrain() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        final BatchConfig batch = batch(drain(BatchSource.KAFKA));

        BatchAccessMethods.addAll(test, metadata(), flags(true), batch);

        assertThat(test.methodSpecs).extracting(method -> method.name)
            .containsExactly(DRAIN_PATH_HOOK, "getDrainMessageBody", PUBLISH_HOOK, COUNT_PATH_HOOK);
        assertThat(returnedLiteral(test, DRAIN_PATH_HOOK)).isEqualTo("\"palletdrain\"");
        assertThat(method(test, PUBLISH_HOOK).code).hasToString("kafkaTemplate.send(\"pallets\", payload).join();\n");
        assertThat(test.fieldSpecs).extracting(field -> field.name).containsExactly("kafkaTemplate");
        assertThat(FtMixinGates.batchDrainApplies(metadata(), flags(true), batch)).isTrue();
    }

    @Test
    void shouldOmitDrainSuiteWhenDrainReadsJms() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        final BatchConfig batch = batch(drain(BatchSource.JMS));

        BatchAccessMethods.addAll(test, metadata(), flags(true), batch);

        assertThat(test.methodSpecs).isEmpty();
        assertThat(test.fieldSpecs).isEmpty();
        assertThat(FtMixinGates.batchDrainApplies(metadata(), flags(true), batch)).isFalse();
    }

    @Test
    void shouldEmitOneCountPathWhenLoadAndDrainBothApply() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        BatchAccessMethods.addAll(test, metadata(), flags(true), batch(load(), drain(BatchSource.KAFKA)));

        assertThat(test.methodSpecs).extracting(method -> method.name).containsOnlyOnce(COUNT_PATH_HOOK);
    }

    @Test
    void shouldKeepCountPathAnotherSuiteDeclaredWhenLoadApplies() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        test.addMethod(FtOverrideMethods.stringReturn(COUNT_PATH_HOOK, "$.page.totalElements"));

        BatchAccessMethods.addAll(test, metadata(), flags(true), batch(load()));

        assertThat(test.methodSpecs).extracting(method -> method.name).containsExactly(COUNT_PATH_HOOK, LOAD_PATH_HOOK);
    }

    @Test
    void shouldEmitCustomJobPathWhenEntityDeclaresCustomJob() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        final BatchConfig batch
            = batch(BatchJobSpec.custom("PalletRestock", "restockReader", "restockWriter", "", CHUNK));

        BatchAccessMethods.addAll(test, metadata(), flags(false), batch);

        assertThat(test.methodSpecs).extracting(method -> method.name).containsExactly(CUSTOM_PATH_HOOK);
        assertThat(returnedLiteral(test, CUSTOM_PATH_HOOK)).isEqualTo("\"palletrestock\"");
        assertThat(FtMixinGates.batchCustomJobApplies(metadata(), batch)).isTrue();
    }

    @Test
    void shouldOmitLoadSuiteWhenEntityServesNoFindAll() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        final BatchConfig batch = batch(load());

        BatchAccessMethods.addAll(test, metadata(), flags(false), batch);

        assertThat(test.methodSpecs).isEmpty();
        assertThat(FtMixinGates.batchLoadApplies(metadata(), flags(false), batch)).isFalse();
    }

    private static BatchJobSpec load() {

        return BatchJobSpec.dbLoad("PalletLoad", "SELECT * FROM legacy_pallet", "legacy_id", CHUNK);
    }

    private static BatchJobSpec drain(final BatchSource source) {

        return BatchJobSpec.drain("PalletDrain", source, TOPIC, CHUNK);
    }

    private static BatchConfig batch(final BatchJobSpec... jobs) {

        return new BatchConfig(List.of(jobs));
    }

    private static MethodSpec method(final TypeSpec.Builder test, final String hook) {

        return test.methodSpecs.stream().filter(candidate -> hook.equals(candidate.name)).findFirst().orElseThrow();
    }

    private static String returnedLiteral(final TypeSpec.Builder test, final String hook) {

        final String code = method(test, hook).code.toString().trim();
        return code.substring("return ".length(), code.length() - 1);
    }

    private static EntityMetadata metadata() {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName pallet = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, pallet, pallet)
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor("label", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/pallets")
            .persistence("pallet", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }

    private static ControllerSurfaceFlags flags(final boolean findAll) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(false, false, findAll, false),
            ControllerSurfaceFlags.Queries.NONE, ControllerSurfaceFlags.Writes.NONE,
            new ControllerSurfaceFlags.Bulk(true, false, false, false, false, false, false),
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
