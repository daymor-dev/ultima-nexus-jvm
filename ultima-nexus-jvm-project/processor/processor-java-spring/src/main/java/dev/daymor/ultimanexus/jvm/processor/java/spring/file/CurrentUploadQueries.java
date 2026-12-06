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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentNames;

/**
 * Emits the repository methods of an attachment that keeps, per owner, which upload is current.
 *
 * <p>
 * An upload to an attachment holding one file — or one files are derived from — records its rows first
 * and then moves the owner's current upload to itself, in one short transaction: it claims the owner's row
 * of the current-upload table ({@code INSERT … ON CONFLICT DO NOTHING}), and when another upload already
 * holds it, locks that row ({@code SELECT … FOR UPDATE}) and moves it. The database serialises two uploads
 * of one owner on that row, so the later move wins and each learns which upload it replaced; the rows of
 * that upload, and only those, are then removed. An upload still being written is never removed, so two
 * overlapping uploads leave the attachment holding the later one, never neither. Reads join the table, so
 * they see only the files of the current upload.
 * </p>
 *
 * <p>
 * On the JPA and Spring Data JDBC stacks each method carries its SQL (JPA's {@code @Query(nativeQuery = true)}, JDBC's
 * always-native {@code @Query}); on the jOOQ stack the repository interface declares them and the generated jOOQ
 * repository implements them. {@code promote} is the same default method on all of them.
 * </p>
 *
 * {@snippet :
 *
 * CurrentUploadQueries queries
 *     = new CurrentUploadQueries(UUID_TYPE, fileEntity, "recording_artwork_file", "recording_artwork_current");
 * builder.addMethods(queries.ownerMethods(true)).addMethods(queries.readMethods(true));
 * }
 *
 * @param  ownerIdType    the owning entity's id type.
 * @param  fileEntityType the attachment's metadata entity.
 * @param  fileTable      the attachment's file table.
 * @param  currentTable   the current-upload table governing it.
 * @param  jdbc           whether the repository is a Spring Data JDBC one, which carries Spring Data JDBC's own
 *                        {@code @Query} and {@code @Modifying} instead of JPA's.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
@Internal
public record CurrentUploadQueries(
    TypeName ownerIdType, ClassName fileEntityType, String fileTable, String currentTable, boolean jdbc) {

    /** Moves the owner's current upload to a new one and answers the one it replaced. */
    public static final String PROMOTE = "promote";

    /** Lets go of the owner's current upload when it is the one removed. */
    public static final String RELEASE = "releaseCurrent";

    /** Reads the files of the owner's current upload. */
    public static final String FIND_CURRENT = "findCurrentByOwnerId";

    /** Reads the files one upload recorded. */
    public static final String FIND_BY_SOURCE = "findByOwnerIdAndSourceId";

    /** Claims the owner's row of the current-upload table when nobody holds it yet. */
    public static final String CLAIM = "claimCurrent";

    /** The generated repository method making an upload current only when the owner holds none. */
    public static final String CLAIM_IF_EMPTY = "claimIfEmpty";

    /** Locks the owner's row of the current-upload table and reads it. */
    public static final String LOCK = "lockCurrent";

    /** Points the owner's row at another upload. */
    public static final String MOVE = "moveCurrent";

    /** Reads, without locking, which upload is the owner's current one. */
    public static final String CURRENT_SOURCE = "findCurrentSourceId";

    /** Opens a statement removing rows. */
    private static final String DELETE_FROM = "DELETE FROM ";

    /** Removes one file row by its identifier. */
    private static final String DELETE_ROW_BY_ID = "deleteRowById";

    /** The owner parameter. */
    private static final String OWNER_ID = "ownerId";

    /** The upload parameter. */
    private static final String SOURCE_ID = "sourceId";

    /** The {@code value} annotation member. */
    private static final String VALUE = "value";

    /** Opens the reads of the upload an owner's row names. */
    private static final String SELECT_SOURCE = "SELECT source_id FROM ";

    /** Binds the owner in every statement. */
    private static final String WHERE_OWNER = " WHERE owner_id = :ownerId";

    /**
     * Creates the queries of a JPA or jOOQ repository.
     *
     * @param ownerIdType    the owning entity's id type.
     * @param fileEntityType the attachment's metadata entity.
     * @param fileTable      the attachment's file table.
     * @param currentTable   the current-upload table governing it.
     */
    public CurrentUploadQueries(
        final TypeName ownerIdType, final ClassName fileEntityType, final String fileTable, final String currentTable) {

        this(ownerIdType, fileEntityType, fileTable, currentTable, false);
    }

    /**
     * The methods removing one file row, which every attachment's repository declares.
     *
     * <p>
     * {@code deleteRowById} removes the row by one statement on its identifier and answers how many rows that
     * was; {@code delete} answers whether this call removed it. A row another transaction removed first — a
     * derivation job taking back what it wrote, a request removing the upload — is left alone instead of
     * failing the flush of an entity that no longer has a row.
     * </p>
     *
     * @param  fileEntityType the attachment's metadata entity.
     * @param  fileTable      the attachment's file table.
     * @param  withQueries    whether {@code deleteRowById} carries its SQL (JPA) or is left to an implementation
     *                        (jOOQ).
     * @return                the two methods.
     */
    public static
        List<MethodSpec> rowRemoval(final ClassName fileEntityType, final String fileTable, final boolean withQueries) {

        return rowRemoval(fileEntityType, fileTable, withQueries, false);
    }

    /**
     * Declares the removal of one file row by its identifier.
     *
     * {@snippet :
     *
     * List<MethodSpec> methods = CurrentUploadQueries.rowRemoval(fileEntity, "track_file", true, true);
     * }
     *
     * @param  fileEntityType the attachment's metadata entity.
     * @param  fileTable      the attachment's file table.
     * @param  withQueries    whether the methods carry their SQL.
     * @param  jdbc           whether the repository is a Spring Data JDBC one.
     * @return                the methods.
     */
    public static List<MethodSpec> rowRemoval(
        final ClassName fileEntityType, final String fileTable, final boolean withQueries, final boolean jdbc) {

        final MethodSpec.Builder remove = MethodSpec.methodBuilder(DELETE_ROW_BY_ID)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(TypeName.INT);

        if (withQueries) {

            remove.addAnnotation(modifying(jdbc))
                .addAnnotation(SpringFileClassNames.TRANSACTIONAL)
                .addAnnotation(nativeQuery(DELETE_FROM + fileTable + " WHERE id = :id", jdbc));
        }
        remove.addParameter(param(TypeName.get(UUID.class), "id", withQueries));

        return List.of(remove.build(),
            MethodSpec.methodBuilder("delete")
                .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
                .returns(TypeName.BOOLEAN)
                .addParameter(fileEntityType, "entity")
                .addStatement("return $N(entity.getId()) > 0", DELETE_ROW_BY_ID)
                .build());
    }

    /**
     * The queries of the attachment a controller or attachment service is generated for.
     *
     * @param  config the attachment's storage and naming configuration.
     * @param  shape  the attachment's shape; its current-upload table must not be empty.
     * @return        the queries.
     */
    public static CurrentUploadQueries of(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        return new CurrentUploadQueries(config.ownerIdType(), config.fileEntityType(),
            AttachmentNames.fileTableOf(config.entitySimpleName()), shape.currentTable(), false);
    }

    /**
     * The methods of the attachment whose uploads move the current one.
     *
     * @param  withQueries whether each method carries its SQL (JPA) or is left to an implementation (jOOQ).
     * @return             the methods, {@code promote} and the unlocked read of the current upload among them.
     */
    public List<MethodSpec> ownerMethods(final boolean withQueries) {

        final TypeName uuid = TypeName.get(UUID.class);
        final List<MethodSpec> methods = new ArrayList<>();
        methods.add(
            query(CLAIM, TypeName.INT, withQueries, true, claimSql()).addParameter(sourceParam(withQueries)).build());
        methods.add(
            query(LOCK, ParameterizedTypeName.get(ClassName.get(Optional.class), uuid), withQueries, false, lockSql())
                .build());
        methods.add(
            query(MOVE, TypeName.INT, withQueries, true, moveSql()).addParameter(sourceParam(withQueries)).build());
        methods.add(transactional(
            query(RELEASE, TypeName.INT, withQueries, true, releaseSql()).addParameter(sourceParam(withQueries)))
            .build());
        methods.add(query(CURRENT_SOURCE, ParameterizedTypeName.get(ClassName.get(Optional.class), uuid), withQueries,
            false, currentSourceSql()).build());
        methods.add(promote());
        methods.add(claimIfEmpty());
        return methods;
    }

    /**
     * The reads every attachment of the family shares: the files of one upload, and, for an attachment read
     * through the current upload, the files of that one.
     *
     * @param  withQueries  whether each method carries its SQL (JPA) or is left to an implementation (jOOQ).
     * @param  readsCurrent whether the attachment's reads go through the current upload.
     * @return              the methods.
     */
    public List<MethodSpec> readMethods(final boolean withQueries, final boolean readsCurrent) {

        final TypeName rows = ParameterizedTypeName.get(ClassName.get(List.class), fileEntityType);
        final List<MethodSpec> methods = new ArrayList<>();
        methods.add(MethodSpec.methodBuilder(FIND_BY_SOURCE)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(rows)
            .addParameter(param(ownerIdType, OWNER_ID, false))
            .addParameter(param(TypeName.get(UUID.class), SOURCE_ID, false))
            .build());

        if (readsCurrent) {

            methods.add(query(FIND_CURRENT, rows, withQueries, false, currentRowsSql()).build());
        }
        return methods;
    }

    /**
     * Claims the owner's row when nobody holds it yet; changes one row exactly when this upload is the first.
     *
     * @return the statement, binding {@code :ownerId} and {@code :sourceId}.
     */
    public String claimSql() {

        return "INSERT INTO "
            + currentTable
            + " (owner_id, source_id) VALUES (:ownerId, :sourceId)"
            + " ON CONFLICT (owner_id) DO NOTHING";
    }

    /**
     * Locks the owner's row until the transaction ends, reading the upload it names.
     *
     * @return the statement, binding {@code :ownerId}.
     */
    public String lockSql() {

        return SELECT_SOURCE + currentTable + WHERE_OWNER + " FOR UPDATE";
    }

    /**
     * Reads which upload is the owner's current one, taking no lock.
     *
     * <p>
     * For a background derivation deciding whether the upload it was scheduled for is still worth deriving:
     * a newer upload may have replaced it while the job waited, and deriving the replaced one would only store
     * files no reader sees.
     * </p>
     *
     * @return the statement, binding {@code :ownerId}.
     */
    public String currentSourceSql() {

        return SELECT_SOURCE + currentTable + WHERE_OWNER;
    }

    /**
     * Points the owner's row at another upload.
     *
     * @return the statement, binding {@code :ownerId} and {@code :sourceId}.
     */
    public String moveSql() {

        return "UPDATE " + currentTable + " SET source_id = :sourceId" + WHERE_OWNER;
    }

    /**
     * Removes the owner's row while it still names the upload being removed.
     *
     * @return the statement, binding {@code :ownerId} and {@code :sourceId}.
     */
    public String releaseSql() {

        return DELETE_FROM + currentTable + WHERE_OWNER + " AND source_id = :sourceId";
    }

    /**
     * Reads the owner's files of the current upload, ordered by filename.
     *
     * @return the statement, binding {@code :ownerId}.
     */
    public String currentRowsSql() {

        return "SELECT f.* FROM "
            + fileTable
            + " f JOIN "
            + currentTable
            + " c ON c.owner_id = f.owner_id AND c.source_id = f.source_id"
            + " WHERE f.owner_id = :ownerId ORDER BY f.filename";
    }

    // Claiming first means two first uploads of one owner never both insert: the second waits on the
    // first's row and then finds it. Only then is there a row to lock.
    private MethodSpec promote() {

        return transactional(MethodSpec.methodBuilder(PROMOTE)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(ParameterizedTypeName.get(ClassName.get(Optional.class), TypeName.get(UUID.class)))
            .addParameter(param(ownerIdType, OWNER_ID, false))
            .addParameter(param(TypeName.get(UUID.class), SOURCE_ID, false))
            .beginControlFlow("if ($N($N, $N) == 1)", CLAIM, OWNER_ID, SOURCE_ID)
            .addStatement("return $T.empty()", Optional.class)
            .endControlFlow()
            .addStatement("final $T<$T> previous = $N($N)", Optional.class, UUID.class, LOCK, OWNER_ID)
            .addStatement("$N($N, $N)", MOVE, OWNER_ID, SOURCE_ID)
            .addStatement("return previous")).build();
    }

    // The same arbiter as a first promotion: the insert either lands or finds the owner's row, so two uploads
    // racing to fill an empty attachment never both win.
    private MethodSpec claimIfEmpty() {

        return transactional(MethodSpec.methodBuilder(CLAIM_IF_EMPTY)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(TypeName.BOOLEAN)
            .addParameter(param(ownerIdType, OWNER_ID, false))
            .addParameter(param(TypeName.get(UUID.class), SOURCE_ID, false))
            .addStatement("return $N($N, $N) == 1", CLAIM, OWNER_ID, SOURCE_ID)).build();
    }

    private MethodSpec.Builder query(
        final String name, final TypeName returns, final boolean withQuery, final boolean writes, final String sql) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(returns)
            .addParameter(param(ownerIdType, OWNER_ID, withQuery));

        if (!withQuery) {

            return method;
        }

        if (writes) {

            method.addAnnotation(modifying(jdbc));
        }
        return method.addAnnotation(nativeQuery(sql, jdbc));
    }

    private static ClassName modifying(final boolean jdbc) {

        if (jdbc) {

            return SpringFileClassNames.JDBC_MODIFYING;
        }
        return SpringFileClassNames.JPA_MODIFYING;
    }

    // Spring Data JDBC's @Query has no nativeQuery member: every statement it carries is SQL.
    private static AnnotationSpec nativeQuery(final String sql, final boolean jdbc) {

        if (jdbc) {

            return AnnotationSpec.builder(SpringFileClassNames.JDBC_QUERY).addMember(VALUE, "$S", sql).build();
        }
        return AnnotationSpec.builder(SpringFileClassNames.JPA_QUERY)
            .addMember(VALUE, "$S", sql)
            .addMember("nativeQuery", "true")
            .build();
    }

    private static MethodSpec.Builder transactional(final MethodSpec.Builder method) {

        return method.addAnnotation(SpringFileClassNames.TRANSACTIONAL);
    }

    private static ParameterSpec sourceParam(final boolean bound) {

        return param(TypeName.get(UUID.class), SOURCE_ID, bound);
    }

    private static ParameterSpec param(final TypeName type, final String name, final boolean bound) {

        final ParameterSpec.Builder parameter = ParameterSpec.builder(type, name);

        if (bound) {

            parameter.addAnnotation(
                AnnotationSpec.builder(SpringFileClassNames.DATA_PARAM).addMember(VALUE, "$S", name).build());
        }
        return parameter.build();
    }
}
