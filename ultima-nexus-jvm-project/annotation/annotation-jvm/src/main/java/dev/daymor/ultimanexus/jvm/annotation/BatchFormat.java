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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The file format a batch import or export maps the entity to and from.
 *
 * <p>
 * Chosen per direction on {@link BatchImport#format()} /
 * {@link BatchExport#format()}. The generated Spring Batch job emits a matching
 * reader or writer: a delimited flat-file component for {@link #CSV}, a
 * JSON-array component for {@link #JSON}. An entity may import in one format
 * and export in another.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BatchImport
 * @see    BatchExport
 * @since  0.9.0
 */
public enum BatchFormat {

    /**
     * A delimited flat file — one comma-separated record per line, with a
     * header row naming the columns. The generated reader tokenizes each line
     * onto the entity's request record; the writer aggregates each row with a
     * leading header.
     */
    CSV,

    /**
     * A JSON array of the entity's request records. The generated reader
     * streams the array item by item; the writer emits a well-formed JSON
     * array. Suited to entities whose fields do not flatten cleanly to
     * columns.
     */
    JSON
}
