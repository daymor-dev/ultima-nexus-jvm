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

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Origin;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Tables;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Tenancy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive attachment service and background derivation of a {@code @TenantScoped} entity: the
 * tenant is read from the subscriber's context and starts every object key.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFileAttachmentsTenantTest {

    /** The reactive tenant seam the service resolves the tenant through. */
    private static final String SEAM = "private final R2dbcTenancy tenancy;";

    /** The first line of the tenant-keyed write. */
    private static final String KEYED = "return tenancy.tenant().flatMap(tenant -> {";

    /** The key of a stored object. */
    private static final String PREFIXED_KEY = "final String key = TenantObjectKey.prefixOf(tenant) + fileId + \"-\"";

    /** The key of a derived file. */
    private static final String DERIVED_KEY = PREFIXED_KEY + " + file.name();";

    @Test
    void shouldStartEveryObjectKeyWithTheTenantOfTheSubscribersContext() {

        for (final Tenancy tenancy: List.of(Tenancy.ROW_LEVEL, Tenancy.SCHEMA)) {

            final String service = service(tenancy);

            assertThat(service).contains(SEAM, KEYED, PREFIXED_KEY + " + filename;")
                .contains("this.tenancy = R2dbcTenancy.rowLevel(tenantContext);")
                .doesNotContain("final String key = fileId");
        }
    }

    @Test
    void shouldRecordTheObjectOnlyOnceTheTenantIsKnown() {

        final String service = service(Tenancy.ROW_LEVEL);

        assertThat(service.indexOf(KEYED)).isPositive().isLessThan(service.indexOf("log.object(BUCKET, key)"));
    }

    @Test
    void shouldKeepAnEntityNoTenantOwnsKeyedByItself() {

        final String service = service(Tenancy.NONE);

        assertThat(service).contains("final String key = fileId + \"-\" + filename;")
            .doesNotContain("tenancy")
            .doesNotContain("TenantObjectKey");
    }

    @Test
    void shouldKeyTheFilesDerivedInTheUploadAndInTheBackgroundUnderTheTenant() {

        final String upload
            = new ReactiveFileAttachmentsGenerator(ReactiveFileFixtures.config("TrackArtwork", "artwork"),
                shape(ReactiveFileFixtures.artwork(), Tenancy.ROW_LEVEL)).generate().toString();
        final String job = new ReactiveDerivationJobGenerator(ReactiveFileFixtures.config("TrackCover", "cover"),
            shape(ReactiveFileFixtures.cover(), Tenancy.ROW_LEVEL), ReactiveFileFixtures.backdropDerivation())
            .generate()
            .toString();

        assertThat(upload).contains(DERIVED_KEY);
        assertThat(job).contains(SEAM, DERIVED_KEY);
    }

    private static String service(final Tenancy tenancy) {

        return new ReactiveFileAttachmentsGenerator(ReactiveFileFixtures.config("TrackAudio", "audio"),
            new AttachmentShape(false, Origin.UPLOADED, List.of(), List.of(),
                ClassName.get("com.example", "TrackAudioFileAttachments"), new Tables("", "", tenancy), List.of()))
            .generate()
            .toString();
    }

    private static AttachmentShape shape(final AttachmentShape base, final Tenancy tenancy) {

        return new AttachmentShape(base.single(), base.origin(), base.inspectors(), base.derivations(),
            base.attachmentsType(), new Tables(base.currentTable(), base.blobTable(), tenancy), base.variants());
    }
}
