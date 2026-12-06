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
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@code @StoreFile} gates of {@link FtMixinGates}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FtMixinGatesStoreFileTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Beacon";

    /** The exercised attachment's name. */
    private static final String ATTACHMENT = "logo";

    @Test
    void shouldMixInSingleSuiteWhenExercisedAttachmentHoldsOneFile() {

        final List<ClassName> mixins = FtMixinGates.capabilityInterfaces(metadata(), flags(), capabilities(true));

        assertThat(mixins).contains(SpringTestClassNames.FT_STORE_FILE_RANGE_TEST,
            SpringTestClassNames.FT_STORE_FILE_SINGLE_TEST);
    }

    @Test
    void shouldLeaveSingleSuiteOutWhenAttachmentHoldsManyFiles() {

        final List<ClassName> mixins = FtMixinGates.capabilityInterfaces(metadata(), flags(), capabilities(false));

        assertThat(mixins).contains(SpringTestClassNames.FT_STORE_FILE_RANGE_TEST)
            .doesNotContain(SpringTestClassNames.FT_STORE_FILE_SINGLE_TEST);
    }

    private static FtCapabilityConfigs capabilities(final boolean single) {

        final StoreFileConfig attachment = new StoreFileConfig(true, ATTACHMENT, "", "", List.of(),
            FileDisposition.AUTO, new AttachmentRole(single, "", "", List.of()));

        return new FtCapabilityConfigs(attachment, EventsConfig.disabled(), CacheControlSpec.disabled(),
            BatchConfig.disabled(), false, BulkSafety.INHERIT, false);
    }

    private static EntityMetadata metadata() {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName beacon = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, beacon, beacon)
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor("label", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/beacons")
            .persistence("beacon", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }

    private static ControllerSurfaceFlags flags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(false, false, true, false),
            ControllerSurfaceFlags.Queries.NONE, new ControllerSurfaceFlags.Writes(true, false, false, false, false),
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }
}
