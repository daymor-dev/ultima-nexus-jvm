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

package dev.daymor.ultimanexus.jvm.processor.source;

import com.squareup.javapoet.JavaFile;

/**
 * Where a metadata resolver writes what it generates: Java sources, raw
 * source text, and resources beside the compiled classes.
 *
 * <p>
 * Each write that concerns one declaration reports a failure as an error
 * against that declaration, so the build stops where the cause is. The
 * aggregate writes derive from every declaration processed, so a backend
 * tracking incremental dependencies marks them as depending on all sources.
 * </p>
 *
 * {@snippet :
 *
 * environment.output().write(javaFile, type);
 * environment.output().writeResource("META-INF/grpc/company.proto", proto, type);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SourceOutput {

    /**
     * Writes a generated Java file, reporting any failure as an error against
     * the originating declaration.
     *
     * @param javaFile the file to write
     * @param origin   the declaration the file was generated from
     */
    void write(JavaFile javaFile, SourceElement origin);

    /**
     * Writes a generated source file from already-rendered text, reporting any
     * failure as an error against the originating declaration.
     *
     * <p>
     * Some generators render their output as source text rather than building
     * a {@link JavaFile} — a record whose shape is decided at generation time,
     * for instance. Those cannot go through
     * {@link #write(JavaFile, SourceElement)}, so this is the neutral peer of
     * a raw filer write.
     * </p>
     *
     * @param qualifiedName the generated type's fully qualified name
     * @param source        the rendered source text
     * @param origin        the declaration the file was generated from
     */
    void writeSource(String qualifiedName, String source, SourceElement origin);

    /**
     * Writes a generated non-source resource alongside the compiled classes,
     * reporting any failure as an error against the originating declaration.
     *
     * <p>
     * A transport contract is a build-time input to another tool rather than a
     * Java type — a {@code .proto} compiled by protoc, a {@code .graphqls} read
     * by the schema loader — so it cannot go through
     * {@link #write(JavaFile, SourceElement)} or
     * {@link #writeSource(String, String, SourceElement)}. The path is relative
     * to the class output root and uses {@code /} separators regardless of
     * platform.
     * </p>
     *
     * @param path    the resource path relative to the class output root
     * @param content the rendered resource content
     * @param origin  the declaration the resource was generated from
     */
    void writeResource(String path, String content, SourceElement origin);

    /**
     * Writes a generated resource whose content is fixed and shared by every
     * declaration that needs it, and reports whether this call was the one that
     * wrote it.
     *
     * <p>
     * A schema's root types are the same text no matter which entity pulls them
     * in, so each entity asks for them and only the first request writes.
     * Attempting the same path twice is the expected case here rather than a
     * failure, which is what separates this from
     * {@link #writeResource(String, String, SourceElement)}.
     * </p>
     *
     * @param  path    the resource path relative to the class output root
     * @param  content the rendered resource content
     * @param  origin  the declaration that requested the resource
     * @return         {@code true} when this call wrote the resource,
     *                 {@code false} when it already existed
     */
    boolean writeResourceOnce(String path, String content, SourceElement origin);

    /**
     * Writes a generated resource accumulated across the whole compilation,
     * never reporting a failure.
     *
     * <p>
     * A project-wide artefact — a static-analysis filter, schema
     * documentation — is advisory build output, not part
     * of the program. Failing to write one leaves the build correct but
     * missing that artefact, which is self-correcting on the next successful
     * build, so a write error here must never break compilation. That is what
     * separates this from
     * {@link #writeResource(String, String, SourceElement)}, whose output a
     * downstream tool depends on and whose failure is therefore an error.
     * </p>
     *
     * <p>
     * The content is derived from every declaration processed rather than from
     * one of them, so a backend tracking incremental dependencies must mark
     * this output as depending on all sources.
     * </p>
     *
     * @param path    the resource path relative to the class output root
     * @param content the rendered resource content
     */
    void writeAggregateResource(String path, String content);

    /**
     * Writes a generated resource accumulated across the whole compilation,
     * reporting a failure as a compilation error.
     *
     * <p>
     * Unlike the advisory output of
     * {@link #writeAggregateResource(String, String)}, some aggregate artefacts
     * are what the application runs on — a database migration is the schema
     * itself. Losing one silently leaves a build that compiles and then fails at
     * start-up, or worse, one that starts against a schema the rest of the
     * migration no longer describes. A failure to write it is therefore an
     * error, so the build stops where the cause is.
     * </p>
     *
     * <p>
     * Like {@link #writeAggregateResource(String, String)}, the content derives
     * from every declaration processed, so a backend tracking incremental
     * dependencies must mark it as depending on all sources.
     * </p>
     *
     * {@snippet :
     * environment.output().writeRequiredAggregateResource("META-INF/db/migration/V001__create_company.sql", ddl);
     * }
     *
     * @param path    the resource path relative to the class output root
     * @param content the rendered resource content
     */
    void writeRequiredAggregateResource(String path, String content);
}
