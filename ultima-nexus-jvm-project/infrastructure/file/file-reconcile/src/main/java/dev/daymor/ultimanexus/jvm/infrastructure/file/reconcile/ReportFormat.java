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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.io.PrintWriter;

/**
 * The formats a reconciliation report can be written in.
 *
 * @author Malcolm Rozé
 * @see    ReportWriter
 * @since  0.9.0
 */
public enum ReportFormat {

    /** Lines for a person, one finding per line. */
    TEXT,

    /** One JSON document for a program, written while the findings arrive. */
    JSON;

    /**
     * Creates the writer of this format.
     *
     * @param  out where the report goes.
     * @return     the writer.
     */
    public ReportWriter writer(final PrintWriter out) {

        if (this == JSON) {

            return new JsonReport(out);
        }
        return new TextReport(out);
    }
}
