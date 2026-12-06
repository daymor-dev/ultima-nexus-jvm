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
 * The distance pgvector ranks by, with the operator class an index on it
 * needs and the conversion of a distance to a similarity in {@code [0, 1]}.
 *
 * {@snippet :
 *
 * PgVectorMetric metric = PgVectorMetric.COSINE;
 *
 * String order = "embedding " + metric.operator() + " query";
 * }
 *
 * @author Malcolm Rozé
 * @see    PgVectorSettings
 * @since  0.9.0
 */
public enum PgVectorMetric {

    /** Cosine distance, {@code <=>}: the right choice for text embeddings. */
    COSINE("<=>", "vector_cosine_ops", "1 - (%s)"),

    /** Euclidean (L2) distance, {@code <->}. */
    EUCLIDEAN("<->", "vector_l2_ops", "1 / (1 + (%s))"),

    /** Negative inner product, {@code <#>}: for vectors normalised to unit length. */
    INNER_PRODUCT("<#>", "vector_ip_ops", "(1 - (%s)) / 2");

    /** The pgvector distance operator. */
    private final String sqlOperator;

    /** The operator class an index on this distance is built with. */
    private final String indexOperatorClass;

    /** The SQL turning a distance expression into a similarity. */
    private final String similarityFormat;

    PgVectorMetric(final String operator, final String operatorClass, final String similarity) {

        this.sqlOperator = operator;
        this.indexOperatorClass = operatorClass;
        this.similarityFormat = similarity;
    }

    /**
     * The pgvector distance operator.
     *
     * @return the operator, such as {@code <=>}.
     */
    public String operator() {

        return sqlOperator;
    }

    /**
     * The operator class an index on this distance is built with.
     *
     * @return the operator class, such as {@code vector_cosine_ops}.
     */
    public String operatorClass() {

        return indexOperatorClass;
    }

    /**
     * Wraps a distance expression into the SQL computing its similarity.
     *
     * @param  distance the SQL distance expression.
     * @return          the SQL similarity expression, higher meaning closer.
     */
    public String similarity(final String distance) {

        return similarityFormat.formatted(distance);
    }
}
