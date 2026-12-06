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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig.ReadGrantConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceTypeRef;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@code alsoReadableBy} and {@code readableVia} are accepted on the relational stores when well formed,
 * and refused with an error naming the declaration otherwise: for a missing property, and for a grant entity that
 * does not fit or is stored another way.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "checkstyle:MethodCount"
})
class OwnershipNamedSubjectsPreconditionTest {

    /** The text {@code inviter}, which several cases share. */
    private static final String INVITER = "inviter";

    /** The text {@code java.lang.String}, which several cases share. */
    private static final String STRING_TYPE = "java.lang.String";

    /** The text {@code .ShareStatus}, which several cases share. */
    private static final String SHARE_STATUS_SUFFIX = ".ShareStatus";

    /** The text {@code @PersistR2dbc}, which several cases share. */
    private static final String R2DBC_HINT = "@PersistR2dbc";

    /** The text {@code ghost}, which several cases share. */
    private static final String GHOST = "ghost";

    /** The previewed state. */
    private static final String INVITED = "INVITED";

    /** A value no enum declares. */
    private static final String NOPE = "NOPE";

    /** The annotation member listing the previewed properties. */
    private static final String PREVIEW_FIELDS = "previewFields";

    /** The text {@code ACCEPTED}, which several cases share. */
    private static final String ACCEPTED = "ACCEPTED";

    /** The text {@code playlist}, which several cases share. */
    private static final String TARGET = "playlist";

    /** The text {@code invitee}, which several cases share. */
    private static final String INVITEE = "invitee";

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The owned entity's simple name. */
    private static final String PLAYLIST = "Playlist";

    /** The grant entity's qualified name. */
    private static final String SHARE = PACKAGE + ".PlaylistShare";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The status property of the grant entity. */
    private static final String STATUS = "status";

    /** The package of the annotations that persist an entity. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The simple name of the annotation persisting with Spring Data JDBC. */
    private static final String PERSIST_JDBC = "PersistJdbc";

    /** The processor option naming the build's default backend. */
    private static final String DEFAULT_OPTION = "ultimanexus.persist.default";

    /** The value selecting R2DBC as the build default. */
    private static final String R2DBC_DEFAULT = "r2dbc";

    /** The annotation that persists the grant entity with R2DBC. */
    private static final String PERSIST_R2DBC = "dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc";

    @Test
    void shouldAcceptOneSecondSubjectOnTheR2dbcStore() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final OwnershipConfig config = new OwnershipConfig(true, OWNER, List.of(), false, "", "", INVITEE, List.of());

        assertThat(check(build(config, OutputAdapterKind.R2DBC, INVITEE), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    void shouldAcceptOneSecondSubjectOnEveryRelationalStore() {

        final OwnershipConfig config = new OwnershipConfig(true, OWNER, List.of(), false, "", "", INVITEE, List.of());

        for (final OutputAdapterKind store: List.of(OutputAdapterKind.JPA, OutputAdapterKind.JDBC,
            OutputAdapterKind.JOOQ)) {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            assertThat(check(build(config, store, INVITEE), environment)).as(store.name()).isTrue();
            assertThat(environment.recorded().errors()).isEmpty();
        }
    }

    @Test
    void shouldRefuseOneSecondSubjectNamingNoProperty() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final OwnershipConfig config = new OwnershipConfig(true, OWNER, List.of(), false, "", "", GHOST, List.of());

        assertThat(check(build(config, OutputAdapterKind.R2DBC, INVITEE), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("alsoReadableBy = \"ghost\"");
    }

    @Test
    void shouldRefuseOneSecondSubjectThatIsTheOwnerItself() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final OwnershipConfig config = new OwnershipConfig(true, OWNER, List.of(), false, "", "", OWNER, List.of());

        assertThat(check(build(config, OutputAdapterKind.R2DBC, INVITEE), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("owner property itself");
    }

    @Test
    void shouldAcceptOneGrantNamingAnR2dbcEntityThatPointsAtTheOwnedRow() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.R2DBC), environment))
            .isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptOneGrantWhoseEntityIsStoredLikeTheOwnedOne() {

        for (final String[] store: new String[][] {
            {
                "JPA", ""
            }, {
                "JDBC", PERSIST_JDBC
            }, {
                "JOOQ", "PersistJooq"
            }
        }) {

            final FakeSourceEnvironment environment
                = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, persistAnnotation(store[1])));

            assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.valueOf(store[0])),
                environment)).as(store[0]).isTrue();
            assertThat(environment.recorded().errors()).isEmpty();
        }
    }

    @Test
    void shouldRefuseOneGrantEntityStoredWithAnotherStoreThanTheOwnedOne() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.JPA), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("@PersistJpa");
    }

    @Test
    void shouldRefuseOneGrantNamingAnEntityOfNoCompilation() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("names no entity");
    }

    @Test
    void shouldRefuseOneGrantWhoseTargetIsNotOneReferenceToTheOwnedEntity() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + ".Other", true));

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("to-one reference");
    }

    @Test
    void shouldRefuseOneGrantNamingOnePropertyTheGrantEntityLacks() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(check(build(grantConfig(TARGET, GHOST, STATUS, ACCEPTED), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("subjectProperty = \"ghost\"");
    }

    @Test
    void shouldRefuseOneConditionalGrantWithoutValues() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(check(build(
            new OwnershipConfig(true, OWNER, List.of(), false, "", "", "",
                List.of(new ReadGrantConfig(SHARE, TARGET, INVITEE, STATUS, List.of(), List.of(), List.of()))),
            OutputAdapterKind.R2DBC), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("whenValue");
    }

    @Test
    void shouldRefuseOneGrantValueTheStatusEnumDoesNotDeclare() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, NOPE), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("enum");
    }

    @Test
    void shouldRefuseOneGrantEntityThatHasNoOwnerToCheckTheIssuerAgainst() {

        final FakeSourceEnvironment environment = environmentWith(FakeSourceType
            .withProperties(SHARE, SourceShape.RECORD,
                List.of(FakeSourceProperty.of(TARGET, PACKAGE + '.' + PLAYLIST),
                    FakeSourceProperty.of(INVITEE, STRING_TYPE),
                    FakeSourceProperty.of(STATUS, PACKAGE + SHARE_STATUS_SUFFIX).ofType(statusType())),
                List.of())
            .withAnnotation(FakeSourceAnnotation.of(PERSIST_R2DBC)));

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("@OwnedBy");
    }

    @Test
    void shouldAcceptOneGrantEntityWithNoStoreAnnotationWhenTheBuildDefaultsToR2dbc() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(shareType(PACKAGE + '.' + PLAYLIST, false))
            .withOption(DEFAULT_OPTION, R2DBC_DEFAULT)
            .build();

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.R2DBC), environment))
            .isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseOneGrantEntityWhoseOwnAnnotationNamesAnotherStoreThanTheBuildDefault() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(shareType(PACKAGE + '.' + PLAYLIST, ANNOTATION_PACKAGE + PERSIST_JDBC))
            .withOption(DEFAULT_OPTION, R2DBC_DEFAULT)
            .build();

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(R2DBC_HINT)
            .contains(DEFAULT_OPTION);
    }

    @Test
    void shouldRefuseOneGrantEntityNotPersistedWithR2dbc() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, false));

        assertThat(check(build(grantConfig(TARGET, INVITEE, STATUS, ACCEPTED), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(R2DBC_HINT);
    }

    @Test
    void shouldAcceptOnePreviewOfPropertiesTheOwnedEntityDeclares() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(
            check(build(previewConfig(List.of(INVITED), List.of(INVITEE)), OutputAdapterKind.R2DBC), environment))
            .isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseOnePreviewNamingUnknownProperties() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(check(build(previewConfig(List.of(INVITED), List.of(GHOST)), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(PREVIEW_FIELDS);
    }

    @Test
    void shouldRefuseOnePreviewWithoutFields() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(check(build(previewConfig(List.of(INVITED), List.of()), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(PREVIEW_FIELDS);
    }

    @Test
    void shouldRefuseOnePreviewStateThatAlsoOpensTheRow() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(
            check(build(previewConfig(List.of(ACCEPTED), List.of(INVITEE)), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("both whenValues");
    }

    @Test
    void shouldRefuseOnePreviewStateTheStatusEnumDoesNotDeclare() {

        final FakeSourceEnvironment environment = environmentWith(shareType(PACKAGE + '.' + PLAYLIST, true));

        assertThat(check(build(previewConfig(List.of(NOPE), List.of(INVITEE)), OutputAdapterKind.R2DBC), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("previewValues");
    }

    private static OwnershipConfig previewConfig(final List<String> previewValues, final List<String> previewFields) {

        return new OwnershipConfig(true, OWNER, List.of(), false, "", "", "", List
            .of(new ReadGrantConfig(SHARE, TARGET, INVITEE, STATUS, List.of(ACCEPTED), previewValues, previewFields)));
    }

    private static
        OwnershipConfig grantConfig(final String target, final String subject, final String when, final String value) {

        return new OwnershipConfig(true, OWNER, List.of(), false, "", "", "",
            List.of(new ReadGrantConfig(SHARE, target, subject, when, List.of(value), List.of(), List.of())));
    }

    private static FakeSourceEnvironment environmentWith(final FakeSourceType type) {

        return FakeSourceEnvironment.builder().withType(type).build();
    }

    private static String persistAnnotation(final String simpleName) {

        if (simpleName.isEmpty()) {

            return "";
        }
        return ANNOTATION_PACKAGE + simpleName;
    }

    private static FakeSourceType shareType(final String targetType, final boolean r2dbc) {

        if (r2dbc) {

            return shareType(targetType, PERSIST_R2DBC);
        }
        return shareType(targetType, "");
    }

    private static FakeSourceType shareType(final String targetType, final String persistAnnotation) {

        final FakeSourceType share = FakeSourceType.withProperties(SHARE, SourceShape.RECORD,
            List.of(FakeSourceProperty.of(TARGET, targetType), FakeSourceProperty.of(INVITEE, STRING_TYPE),
                FakeSourceProperty.of(INVITER, STRING_TYPE),
                FakeSourceProperty.of(STATUS, PACKAGE + SHARE_STATUS_SUFFIX).ofType(statusType())),
            List.of());

        if (!persistAnnotation.isEmpty()) {

            return share.withAnnotation(FakeSourceAnnotation.of(persistAnnotation)).withAnnotation(ownedBy());
        }
        return share.withAnnotation(ownedBy());
    }

    private static FakeSourceAnnotation ownedBy() {

        return FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.OwnedBy").with("value", INVITER);
    }

    private static FakeSourceTypeRef statusType() {

        return new FakeSourceTypeRef(PACKAGE + SHARE_STATUS_SUFFIX)
            .resolvingTo(FakeSourceType.of(PACKAGE + SHARE_STATUS_SUFFIX, SourceShape.ENUM, List.of(), List.of())
                .withEnumConstants(List.of(INVITED, ACCEPTED, "DECLINED", "REVOKED")));
    }

    private static boolean check(final EntityMetadata metadata, final FakeSourceEnvironment environment) {

        return OwnershipStorePrecondition.check(metadata,
            FakeSourceType.of(PACKAGE + '.' + PLAYLIST, SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static EntityMetadata build(final OwnershipConfig ownership, final OutputAdapterKind store) {

        return build(ownership, store, INVITEE);
    }

    private static
        EntityMetadata build(final OwnershipConfig ownership, final OutputAdapterKind store, final String second) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final DtoTypology typology
            = DtoTypology.single(ClassName.get(PACKAGE, "PlaylistDto"), ClassName.get(PACKAGE, PLAYLIST),
                ClassName.get(PACKAGE, "PlaylistDtoMapper"), ClassName.get(PACKAGE, "PlaylistEntityMapper"));
        final List<PropertyDescriptor> properties = List.of(string(OWNER), string(second));

        return EntityMetadata.builder()
            .naming(PACKAGE, PLAYLIST, ClassName.get(PACKAGE, PLAYLIST), ClassName.get(PACKAGE, "PlaylistEntity"),
                typology)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/playlists")
            .persistence(TARGET, SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(properties, List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store)))
            .build();
    }

    private static PropertyDescriptor string(final String name) {

        return new PropertyDescriptor(name, ClassName.get(String.class), List.of(), false, false, false, null);
    }
}
