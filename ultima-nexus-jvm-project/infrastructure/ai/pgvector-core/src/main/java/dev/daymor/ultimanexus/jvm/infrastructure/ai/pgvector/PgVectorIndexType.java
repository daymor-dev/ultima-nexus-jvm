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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector;

/**
 * The approximate-nearest-neighbour index created on the embedding column.
 *
 * <p>
 * Without an index every search is an exact scan, which is correct and fast
 * for small collections. An index trades some recall for speed on large ones.
 * </p>
 *
 * {@snippet :
 *
 * PgVectorIndexType type = PgVectorIndexType.HNSW;
 * }
 *
 * @author Malcolm Rozé
 * @see    PgVectorSettings
 * @since  0.9.0
 */
public enum PgVectorIndexType {

    /** No index: exact search. */
    NONE,

    /** Hierarchical navigable small world graph: better recall, built without training data. */
    HNSW,

    /** Inverted file index: smaller and faster to build, best created once the table holds data. */
    IVFFLAT
}
