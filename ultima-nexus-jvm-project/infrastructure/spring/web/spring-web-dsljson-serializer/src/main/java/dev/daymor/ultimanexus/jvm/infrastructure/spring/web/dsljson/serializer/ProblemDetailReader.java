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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.dslplatform.json.BoolConverter;
import com.dslplatform.json.JsonReader;
import com.dslplatform.json.NumberConverter;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/**
 * DSL-JSON reader that deserializes an RFC 9457 JSON payload into a
 * Spring {@link ProblemDetail} instance.
 *
 * <p>
 * The reader parses the standard problem-detail fields ({@code type},
 * {@code title}, {@code status}, {@code detail}, {@code instance})
 * and collects any additional properties into the
 * {@link ProblemDetail#getProperties()} map. Register this reader via
 * {@link ProblemDetailDslJsonCustomizer} or directly on a
 * {@code DslJson} instance.
 * </p>
 *
 * {@snippet :
 * DslJson<Object> dslJson = new DslJson<>();
 * dslJson.registerReader(ProblemDetail.class, new ProblemDetailReader());
 *
 * String json = "{\"type\":\"about:blank\",\"status\":404,\"title\":\"Not Found\"}";
 * byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
 * ProblemDetail problem = dslJson.deserialize(ProblemDetail.class, bytes, bytes.length);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "rawtypes", "PMD.CyclomaticComplexity", "PMD.AvoidLiteralsInIfCondition"
})
public class ProblemDetailReader implements JsonReader.ReadObject<ProblemDetail> {

    /** The RFC 9457 default problem type, applied when a document names none. */
    private static final URI DEFAULT_TYPE = URI.create("about:blank");

    @Override
    @Nullable
    public ProblemDetail read(final JsonReader reader) throws IOException {

        if (reader.wasNull()) {

            return null;
        }

        if (reader.last() != '{') {

            throw reader.newParseError("Expected '{' for object start");
        }

        reader.getNextToken();

        URI type = null;
        String title = null;
        int status = 0;
        String detail = null;
        URI instance = null;
        final Map<String, @Nullable Object> properties = new HashMap<>();

        while (reader.last() != '}') {

            final String key = reader.readKey();

            switch (key) {

                case "type":
                    final String typeStr = reader.readString();
                    try {

                        type = URI.create(typeStr);
                    } catch (final IllegalArgumentException e) {

                        throw new IOException("Invalid URI format for type: " + typeStr, e);
                    }
                    break;
                case "title":
                    title = reader.readString();
                    break;
                case "status":
                    status = NumberConverter.deserializeInt(reader);
                    break;
                case "detail":
                    detail = reader.readString();
                    break;
                case "instance":
                    final String instanceStr = reader.readString();
                    try {

                        instance = URI.create(instanceStr);
                    } catch (final IllegalArgumentException e) {

                        throw new IOException("Invalid URI format for instance: " + instanceStr, e);
                    }
                    break;
                default:
                    final Object value = readValue(reader);
                    properties.put(key, value);
                    break;
            }

            if (reader.getNextToken() == ',') {

                reader.getNextToken();
            }
        }

        final ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detail);

        // RFC 9457 makes `type` optional and defines its absence as `about:blank`, which is what
        // Spring emits for every framework error — so rejecting a body without it refuses the most
        // common problem document there is. The default is applied here because ProblemDetail's
        // getType() returns null rather than the RFC default when nothing was set.
        problemDetail.setType(Objects.requireNonNullElse(type, DEFAULT_TYPE));
        problemDetail.setTitle(title);
        problemDetail.setInstance(instance);

        if (!properties.isEmpty()) {

            // noinspection NullableProblems
            problemDetail.setProperties(properties);
        }

        return problemDetail;
    }

    @Nullable
    private Object readValue(final JsonReader reader) throws IOException {

        final byte last = reader.last();
        return switch (reader.last()) {

            case '"' -> reader.readString();
            case '{' -> readObject(reader);
            case '[' -> readArray(reader);
            case 't', 'f' -> BoolConverter.deserialize(reader);
            case 'n' -> {

                if (!reader.wasNull()) {

                    throw reader.newParseError("Expected null");
                }
                yield null;
            }
            case '-', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' -> NumberConverter.deserializeNumber(reader);
            default -> throw reader.newParseError("Unexpected character: " + (char) last);
        };
    }

    private Map<String, @Nullable Object> readObject(final JsonReader reader) throws IOException {

        final Map<String, @Nullable Object> map = new HashMap<>();
        reader.getNextToken();

        while (reader.last() != '}') {

            final String key = reader.readKey();
            final Object value = readValue(reader);
            map.put(key, value);

            if (reader.getNextToken() == ',') {

                reader.getNextToken();
            }
        }

        return map;
    }

    private List<@Nullable Object> readArray(final JsonReader reader) throws IOException {

        final List<@Nullable Object> list = new ArrayList<>();
        reader.getNextToken();

        while (reader.last() != ']') {

            list.add(readValue(reader));

            if (reader.getNextToken() == ',') {

                reader.getNextToken();
            }
        }

        return list;
    }
}
