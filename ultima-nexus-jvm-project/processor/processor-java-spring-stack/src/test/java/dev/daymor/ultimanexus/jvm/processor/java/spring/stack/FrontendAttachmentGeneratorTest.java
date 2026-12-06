/*
 * Copyright (C) 2026 daymor.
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that an entity with an attachment clients may write to gets an upload on its generated Vaadin form and
 * htmx edit page, stored through the generated attachment service or the typed client, and that an attachment
 * the server computes is never offered.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendAttachmentGeneratorTest {

    /** The generated accessor. */
    private static final String ACCESSOR = "ParcelFrontendAttachmentAccessor";

    /** The uploaded attachment. */
    private static final String LABEL = "label";

    /** The field the owner check reads the row through. */
    private static final String SERVICE_FIELD = "entityService";

    /** The owner-only scope switch. */
    private static final String SCOPES = "TransitionScopes";

    /** The service field the accessor checks the row through. */
    private static final String SERVICE_DECLARATION = "private final ParcelService entityService;";

    /** The call handing the file to the attachment service. */
    private static final String ATTACH = "labelAttachments.attach(id, file)";

    /** The derived attachment. */
    private static final String PREVIEW = "labelPreview";

    @Test
    void shouldStoreThroughTheGeneratedAttachmentServiceOnTheServiceBinding() {

        final String accessor = generated(FrontendGeneratorFixtures.SERVICE, ACCESSOR);

        assertThat(accessor)
            .contains("implements FrontendAttachmentAccessor<UUID>",
                "private final ParcelLabelFileAttachments labelAttachments;",
                "new UiAttachment(\"label\", \"Label\", List.of(\"application/pdf\"), 1048576L)",
                "case \"label\" -> labelAttachments.attach(id, file);")
            .doesNotContain(PREVIEW);
    }

    @Test
    void shouldSendThroughTheTypedClientOnTheClientBinding() {

        final String accessor = generated(FrontendGeneratorFixtures.CLIENT, ACCESSOR);

        assertThat(accessor).contains(
            "case \"label\" -> upload(file, body -> new ParcelClient(transport)" + ".uploadLabelFile(id, body));",
            "ClientFile.of(file.filename(), file.contentType(), file.openStream(), " + "file.size())");
    }

    @Test
    void shouldOfferTheUploadsOnTheVaadinForm() {

        final String form = generated(FrontendGeneratorFixtures.SERVICE, "ParcelFormView");

        assertThat(form).contains("final ParcelFrontendAttachmentAccessor attachments",
            "add(new AttachmentUploads<>(\"Parcel\", attachments, id -> UUID.fromString(id)));");
    }

    @Test
    void shouldLoadTheUploadsOnTheHtmxEditPage() {

        final String controller = generated(FrontendGeneratorFixtures.SERVICE, "ParcelHtmxController");

        assertThat(controller)
            .contains("model.addAttribute(\"unAttachmentsPath\", \"/ui/parcels/\" + id + " + "\"/attachments\");");
    }

    @Test
    void shouldServeTheUploadsFromTheirOwnHtmxController() {

        final String controller = generated(FrontendGeneratorFixtures.SERVICE, "ParcelHtmxAttachmentController");

        assertThat(controller).contains("value = \"/{id}/attachments/{attachment}\"",
            "consumes = \"multipart/form-data\"", "attachments.attach(id, attachment, new UploadedFile(filename",
            "model.addAttribute(\"unAttachments\", HtmxEntityText.attachments(textResolver, \"Parcel\", "
                + "attachments.attachments()));");
    }

    // The service binding stores past the REST routes and their owner check, so the accessor asks the entity's
    // service itself, in the owner-only scope, before the file reaches the attachment service.
    @Test
    void shouldCheckTheCallerMayChangeTheRowBeforeStoringOnTheServiceBindingWhenOwned() {

        final String accessor = ownedAccessor(FrontendGeneratorFixtures.SERVICE);

        assertThat(accessor).contains(SERVICE_DECLARATION);
        assertThat(
            accessor.indexOf("TransitionScopes.call(TransitionScopes.Party.OWNER, () -> entityService.findById(id));"))
            .isNotNegative()
            .isLessThan(accessor.indexOf(ATTACH));
    }

    @Test
    void shouldLeaveTheCheckToTheRestRoutesOnTheClientBindingWhenOwned() {

        assertThat(ownedAccessor(FrontendGeneratorFixtures.CLIENT)).doesNotContain(SERVICE_FIELD)
            .doesNotContain(SCOPES);
    }

    @Test
    void shouldStoreWithoutCheckWhenNotOwned() {

        assertThat(generated(FrontendGeneratorFixtures.SERVICE, ACCESSOR)).doesNotContain(SERVICE_FIELD)
            .doesNotContain(SCOPES);
    }

    // A screen bound to the service adds the file in-process, past the REST routes and their tenant check, so the
    // accessor reads the row through the entity's tenant-confined service before the file reaches the attachment
    // service; with no owner there is no narrower write scope to enter.
    @Test
    void shouldCheckTheRowIsOfTheCallersTenantBeforeStoringOnTheServiceBinding() {

        final String accessor = accessorOf(FrontendGeneratorFixtures.tenantMetadata(FrontendGeneratorFixtures.SERVICE));

        assertThat(accessor).contains(SERVICE_DECLARATION).doesNotContain(SCOPES);
        assertThat(accessor.indexOf("entityService.findById(id);")).isNotNegative()
            .isLessThan(accessor.indexOf(ATTACH));
    }

    @Test
    void shouldLeaveTheTenantCheckToTheRestRoutesOnTheClientBinding() {

        assertThat(accessorOf(FrontendGeneratorFixtures.tenantMetadata(FrontendGeneratorFixtures.CLIENT)))
            .doesNotContain(SERVICE_FIELD);
    }

    private static String ownedAccessor(final String dataAccess) {

        return accessorOf(FrontendGeneratorFixtures.ownedMetadata(dataAccess));
    }

    private static String accessorOf(final EntityMetadata metadata) {

        return new FrontendAttachmentAccessorGenerator(metadata, FrontendGeneratorFixtures.PROCESSOR,
            new FrontendBinding(metadata, metadata.adapterPlan().frontendDirective()), attachments(),
            FrontendGeneratorFixtures.PACKAGE_NAME + ".frontend", ACCESSOR).generate().toString();
    }

    @Test
    void shouldOfferNoUploadWhenNoAttachmentIsWritable() {

        final List<String> names = files(FrontendGeneratorFixtures.SERVICE, StoreFileConfigs.none()).stream()
            .map(file -> file.typeSpec.name)
            .toList();

        assertThat(names).doesNotContain(ACCESSOR);
    }

    private static String generated(final String dataAccess, final String simpleName) {

        return files(dataAccess, attachments()).stream()
            .filter(file -> file.typeSpec.name.equals(simpleName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no generated " + simpleName))
            .toString();
    }

    private static List<JavaFile> files(final String dataAccess, final StoreFileConfigs attachments) {

        final EntityMetadata metadata = FrontendGeneratorFixtures.metadata(dataAccess);
        final List<JavaFile> sink = new ArrayList<>();
        new FrontendViewGenerator(metadata, FrontendGeneratorFixtures.PROCESSOR,
            metadata.adapterPlan().frontendDirective(), Set.of(), ExportConfig.disabled(),
            FrontendViewGenerator.LiveConfig.disabled(), attachments).appendTo(sink);

        return sink;
    }

    private static StoreFileConfigs attachments() {

        final StoreFileConfig label = new StoreFileConfig(true, LABEL, "", "1MB", List.of("application/pdf"),
            FileDisposition.AUTO, new AttachmentRole(true, "", "", List.of()));
        final StoreFileConfig preview = new StoreFileConfig(true, PREVIEW, "", "", List.of(), FileDisposition.AUTO,
            AttachmentRole.derived(LABEL, "previewer"));

        return new StoreFileConfigs(List.of(label, preview));
    }
}
