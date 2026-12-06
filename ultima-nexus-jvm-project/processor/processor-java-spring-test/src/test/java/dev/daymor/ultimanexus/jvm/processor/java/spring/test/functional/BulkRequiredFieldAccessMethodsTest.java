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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BulkRequiredFieldAccessMethods}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkRequiredFieldAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Sprocket";

    /** The generated FT's simple name. */
    private static final String FT_NAME = "SprocketFT";

    /** The required field. */
    private static final String LABEL = "label";

    /** The required-field hook. */
    private static final String REQUIRED_FIELD_HOOK = "getRequiredFieldName";

    /** The bulk-body hook. */
    private static final String BODY_HOOK = "getBulkSaveBodyMissingRequiredField";

    /** The total-count-path hook. */
    private static final String COUNT_PATH_HOOK = "getStoredCountPath";

    @Test
    void shouldEmitEnvelopeWhoseSecondItemMissesRequiredFieldWhenEntityServesBulkSave() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        BulkRequiredFieldAccessMethods.addAll(test, metadata(), flags(true, false));

        assertThat(test.methodSpecs).extracting(method -> method.name)
            .containsExactly(REQUIRED_FIELD_HOOK, BODY_HOOK, COUNT_PATH_HOOK);
        assertThat(returnedLiteral(test, REQUIRED_FIELD_HOOK)).isEqualTo("\"label\"");
        assertThat(returnedLiteral(test, BODY_HOOK)).startsWith("\"{\\\"items\\\":[{\\\"label\\\":")
            .endsWith("},{}]}\"");
        assertThat(returnedLiteral(test, COUNT_PATH_HOOK)).isEqualTo("\"$.totalElementsOrNull\"");
        assertThat(BulkRequiredFieldAccessMethods.mixinOf(metadata(), flags(true, false)))
            .contains(WriteContractTestClassNames.FT_BULK_REQUIRED_FIELD_TEST);
    }

    @Test
    void shouldKeepSingleRequiredFieldHookWhenSingleCreateSuiteDeclaredIt() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        test.addMethod(FtOverrideMethods.stringReturn(REQUIRED_FIELD_HOOK, LABEL));

        BulkRequiredFieldAccessMethods.addAll(test, metadata(), flags(true, false));

        assertThat(test.methodSpecs).extracting(method -> method.name)
            .containsExactly(REQUIRED_FIELD_HOOK, BODY_HOOK, COUNT_PATH_HOOK);
    }

    @Test
    void shouldKeepStoredCountHookWhenBatchSuiteDeclaredIt() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        test.addMethod(FtOverrideMethods.storedCountPath(flags(true, false)));

        BulkRequiredFieldAccessMethods.addAll(test, metadata(), flags(true, false));

        assertThat(test.methodSpecs).extracting(method -> method.name)
            .containsExactly(COUNT_PATH_HOOK, REQUIRED_FIELD_HOOK, BODY_HOOK);
    }

    @Test
    void shouldReadHalTotalWhenCollectionIsHypermedia() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        BulkRequiredFieldAccessMethods.addAll(test, metadata(), flags(true, true));

        assertThat(returnedLiteral(test, COUNT_PATH_HOOK)).isEqualTo("\"$.page.totalElements\"");
    }

    @Test
    void shouldOmitSuiteWhenEntityServesNoFindAll() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        BulkRequiredFieldAccessMethods.addAll(test, metadata(), flags(false, false));

        assertThat(test.methodSpecs).isEmpty();
        assertThat(BulkRequiredFieldAccessMethods.mixinOf(metadata(), flags(false, false))).isEmpty();
    }

    private static String returnedLiteral(final TypeSpec.Builder test, final String hook) {

        final MethodSpec method
            = test.methodSpecs.stream().filter(candidate -> hook.equals(candidate.name)).findFirst().orElseThrow();
        final String code = method.code.toString().trim();
        return code.substring("return ".length(), code.length() - 1);
    }

    private static EntityMetadata metadata() {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName sprocket = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, sprocket, sprocket)
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor(LABEL, ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/sprockets")
            .persistence("sprocket", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }

    private static ControllerSurfaceFlags flags(final boolean findAll, final boolean hateoas) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(false, false, findAll, false),
            ControllerSurfaceFlags.Queries.NONE, ControllerSurfaceFlags.Writes.NONE,
            new ControllerSurfaceFlags.Bulk(true, false, false, false, false, false, false),
            ControllerSurfaceFlags.Contract.NONE,
            new ControllerSurfaceFlags.Behaviour(false, false, hateoas, false, false),
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
