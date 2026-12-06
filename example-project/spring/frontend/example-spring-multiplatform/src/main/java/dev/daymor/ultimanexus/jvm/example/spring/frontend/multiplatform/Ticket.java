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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.DetailView;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.annotation.ListView;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.Step;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.annotation.UiField;
import dev.daymor.ultimanexus.jvm.annotation.Wizard;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ticket entity showcasing an offline-capable multiplatform frontend.
 *
 * <p>
 * {@link GenerateStack} provides the backend and {@link GenerateClient} the
 * typed client the generated screens call. Naming the {@code compose} renderer
 * on {@link GenerateFrontend} makes the generator emit Kotlin Multiplatform
 * screens — state holder, screens, navigation graph — into the multiplatform
 * module beside this one, and {@code offline = true} adds the repository that
 * makes the local store their source of truth.
 * </p>
 *
 * <p>
 * {@link ListView} and {@link DetailView} shape the two views without touching
 * any generated file: the list leads with the fields someone scans for and
 * leaves {@code priority} out, while the detail page shows all four in a
 * different order. Both are honoured by every renderer, and neither narrows
 * what the form can write.
 * </p>
 *
 * <p>
 * {@link Wizard} then splits that form into the two questions a reporter
 * actually answers, so the generated screens page through them instead of
 * showing one wall of inputs. The record is still saved once, at the end.
 * </p>
 *
 * <p>
 * {@link Secured} restricts writing to {@code AGENT}, and the generated Compose
 * screens honour it: the create, edit and delete affordances appear only for a
 * viewer holding that role, while anyone who may read keeps the list and detail
 * views. That is a usability decision, not a security one — the server
 * authorises every call independently and refuses a write from a reader whether
 * or not a button was ever shown.
 * </p>
 *
 * <p>
 * The field types are deliberately mixed: a constrained {@code String}, a
 * number, a {@code boolean}, an enum, and a to-one relationship. Each gets a
 * different generated input control and a different parsing and validation
 * rule, so the example exercises every typed-field path — the enum one in
 * particular, which also makes the generator emit a Kotlin peer of
 * {@link Severity} for the shared source set, and the relationship one, which
 * renders a picker over {@link Team} rather than a text field holding an
 * identifier somebody had to type.
 * </p>
 *
 * <p>
 * Three {@link StoreFile} attachments are declared: the unnamed one, which the
 * generated screens manage, {@code screenshot}, and the {@code screenshotPreview}
 * renditions the server derives from it. The named attachment gets its own
 * endpoints and its own client methods — {@code uploadScreenshotFile},
 * {@code listScreenshotFiles}, {@code downloadScreenshotFile},
 * {@code screenshotFileUrl}, {@code deleteScreenshotFile} — with the same
 * multipart upload and streamed download as the unnamed attachment.
 * </p>
 *
 * <p>
 * Because {@code screenshotPreview} declares {@link ImageRenditions}, the
 * screenshot is the ticket's picture on the generated screens: each list row
 * leads with a wide thumbnail, and the detail screen shows it larger with a
 * control that frames a newly chosen image to sixteen by nine on the device and
 * sends only that crop.
 * </p>
 *
 * <p>
 * The unnamed attachment and {@code log} — the text log a reporter attaches —
 * each get their own section on the detail screen, listing their files with an
 * attach and a remove control; the state holder names the log's members after
 * it ({@code logFiles}, {@code loadLogFiles}, {@code attachLogFile}).
 * </p>
 *
 * <p>
 * The ticket is versioned, which is what makes two devices editing it offline safe. The server
 * returns the version as the {@code ETag} of a single-row read and refuses an update or delete
 * whose {@code If-Match} names an older one with {@code 412 Precondition Failed}; the generated
 * offline repository pushes the version a queued change was based on, so the device whose edit
 * lost is told rather than silently overwritten.
 * </p>
 *
 * {@snippet :
 *
 * Ticket ticket = Ticket.builder().title("printer jam").priority(2).urgent(true).severity(Severity.MAJOR).build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack(entity = @EntityConfig(versioned = true))
@GenerateClient(service = "ticket")
@GenerateFrontend(backends = "compose", offline = true)
@ListView(columns = {
    Ticket.TITLE, Ticket.SEVERITY, "urgent"
}, sortable = Ticket.TITLE, filterable = {
    Ticket.SEVERITY, Ticket.TEAM
})
@Queryable(filterable = true, projections = TicketSummary.class)
@DetailView(fields = {
    Ticket.TITLE, Ticket.SEVERITY, "priority", "urgent"
})
@Wizard(steps = {
    @Step(title = "What happened", fields = {
        Ticket.TITLE, Ticket.SEVERITY
    }), @Step(title = "How urgent", fields = {
        "priority", "urgent"
    })
})
@Secured(readRoles = "REPORTER", writeRoles = "AGENT")
@GenerateTests
@StoreFile
@StoreFile(name = "screenshot", contentTypes = {
    "image/png", "image/jpeg", "image/webp"
}, maxSize = "10MB", single = true)
@StoreFile(name = "log", contentTypes = "text/plain", maxSize = "1MB")
@StoreFile(name = "screenshotPreview", derivedFrom = "screenshot", image = @ImageRenditions(aspect = "16:9", sizes = {
    Ticket.PREVIEW_SMALL_WIDTH, Ticket.PREVIEW_LARGE_WIDTH
}))
public class Ticket implements Identifiable<UUID> {

    /** The width of the screenshot preview a list row shows. */
    static final int PREVIEW_SMALL_WIDTH = 320;

    /** The width of the screenshot preview on the detail screen. */
    static final int PREVIEW_LARGE_WIDTH = 960;

    /** Named in three view declarations and as the list's sort key. */
    static final String TITLE = "title";

    /** Named in three view declarations and as a list filter. */
    static final String SEVERITY = "severity";

    /** The relationship the list filters by and the escalation step is shown with. */
    static final String TEAM = "team";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** What the ticket is about. Required, so the generated form validates it. */
    @NotBlank
    private final String title;

    /** How urgent it is, numerically — generated as a leniently parsed text field. */
    @Nullable
    private final Integer priority;

    /** Whether it needs attention now — generated as a checkbox rather than a text field. */
    @Nullable
    private final Boolean urgent;

    /** How serious it is — an enum, so the shared frontend gets a generated Kotlin peer to offer. */
    @Nullable
    private final Severity severity;

    /**
     * Which team owns it — a to-one relationship, so the generated form renders a picker.
     *
     * <p>
     * A relationship cannot be a text field: the value is another record's identity, so the control
     * is a choice between the teams that exist. The form submits the chosen team's id while the
     * picker shows its name, which is why the target needs a client of its own.
     * </p>
     *
     * <p>
     * No {@code FIND} is declared: that generates a finder on <em>this</em> entity keyed by the
     * team, which is a different question. The picker reads the teams through {@link Team}'s own
     * client. {@code @Filter} exposes the team's identifier as the {@code teamIdIn} filter, which
     * the list's team filter sends.
     * </p>
     */
    @Filter
    @Relationship(type = RelationshipType.MANY_TO_ONE)
    @Nullable
    private final Team team;

    /**
     * The step of the owning team's escalation rota the ticket is at — meaningful only within that
     * team, so the form shows it once a team is chosen, labelled with the team's name, and clears it
     * when the team is cleared.
     */
    @UiField(shownWith = TEAM, label = "Escalation step in {0}")
    @Nullable
    private final Integer escalationStep;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Ticket ticket)) {

            return false;
        }
        return id != null && Objects.equals(id, ticket.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
