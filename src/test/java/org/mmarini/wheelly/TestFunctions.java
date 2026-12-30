/*
 * Copyright (c) 2022-2026 Marco Marini, marco.marini@mmarini.org
 *
 *  Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 *
 *    END OF TERMS AND CONDITIONS
 *
 */

package org.mmarini.wheelly;

import com.fasterxml.jackson.databind.JsonNode;
import org.hamcrest.CustomMatcher;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.jupiter.params.provider.Arguments;
import org.mmarini.Tuple2;
import org.mmarini.wheelly.perception.GridTopology;
import org.mmarini.wheelly.robots.WheellyMessage;
import org.mmarini.yaml.Locator;
import org.nd4j.linalg.api.ndarray.INDArray;
import org.nd4j.linalg.factory.Nd4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.lang.String.format;
import static java.util.Objects.requireNonNull;
import static org.mmarini.Utils.zipWithIndex;
import static org.mmarini.wheelly.rrt.OccupancyMapBuilder.parseMap;
import static org.mmarini.yaml.Utils.fromResource;

public interface TestFunctions {
    Logger logger = LoggerFactory.getLogger(TestFunctions.class);

    static Predicate<? super WheellyMessage> after(long time) {
        return msg -> msg.time() > time;
    }

    static ArgumentJsonParser jsonFileArguments(String resource) throws IOException {
        return new ArgumentJsonParser(fromResource(resource));
    }

    static Matcher<INDArray> matrixCloseTo(long[] shape, double epsilon, float... exp) {
        return matrixCloseTo(Nd4j.create(exp).reshape(shape), epsilon);
    }

    static Matcher<INDArray> matrixCloseTo(INDArray exp, double epsilon) {
        requireNonNull(exp);
        return new CustomMatcher<>(format("INDArray close to %s within +- %f",
                exp,
                epsilon)) {
            @Override
            public void describeMismatch(Object item, Description description) {
                if (item == null) {
                    super.describeMismatch(item, description);
                } else if (item instanceof INDArray ary) {
                    description.appendText("\n     ");
                    if (!Arrays.equals(ary.shape(), exp.shape())) {
                        description.appendText("shape mismatch ")
                                .appendValue(ary.shape())
                                .appendText(" != ")
                                .appendValue(exp.shape());
                    } else if (!ary.dataType().equals(exp.dataType())) {
                        description.appendValue(ary.dataType())
                                .appendText(" != ")
                                .appendValue(exp.dataType());
                    } else {
                        int[] faultIndices = new int[ary.shape().length];
                        boolean completed;
                        double diff = 0;
                        do {
                            if (!ary.getScalar(faultIndices).equalsWithEps(exp.getScalar(faultIndices), epsilon)) {
                                diff = ary.getScalar(faultIndices).sub(exp.getScalar(faultIndices)).getDouble(0);
                                break;
                            }
                            // Increment indices
                            completed = true;
                            for (int n = 0; n < ary.shape().length; n++) {
                                faultIndices[n]++;
                                if (faultIndices[n] < ary.shape()[n]) {
                                    completed = false;
                                    break;
                                }
                                // reset all indices till current dimension
                                for (int i = 0; i <= n; i++) {
                                    faultIndices[i] = 0;
                                }
                            }
                        } while (!completed);
                        description.appendText("element at")
                                .appendValue(faultIndices)
                                .appendText(" value ")
                                .appendValue(ary.getScalar(faultIndices))
                                .appendText(" differs from ")
                                .appendValue(exp.getScalar(faultIndices))
                                .appendText(" by ")
                                .appendValue(diff)
                                .appendText(" (more then ")
                                .appendValue(epsilon)
                                .appendText(")");
                    }
                    description.appendText("\n     ")
                            .appendValue(ary);
                } else {
                    super.describeMismatch(item, description);
                }
            }

            @Override
            public boolean matches(Object o) {
                return o instanceof INDArray
                        && ((INDArray) o).equalsWithEps(exp, epsilon);
            }
        };
    }

    static Matcher<INDArray> matrixShape(long... expShape) {
        requireNonNull(expShape);
        return new CustomMatcher<>(format("INDArray with shape %s",
                Arrays.toString(expShape))) {
            @Override
            public void describeMismatch(Object item, Description description) {
                if (item instanceof INDArray value) {
                    description.appendText("was ")
                            .appendText(Arrays.toString(value.shape()));
                } else {
                    super.describeMismatch(item, description);
                }
            }

            @Override
            public boolean matches(Object o) {
                return o instanceof INDArray
                        && Arrays.equals(((INDArray) o).shape(), expShape);
            }
        };
    }

    static String text(String... lines) {
        return String.join("\n", lines) + "\n";
    }

    /**
     * Blocks execution and repeatedly invokes the designated simulation stepping routine
     * until at least one of the tracked message destination lists registers an incoming packet.
     * <p>
     * This utility tracks initial list counts to detect changes across concurrent reactive
     * streams during verification testing loops.
     * </p>
     *
     * @param <T>      the underlying generic data type handled by the message registries
     * @param stepOver the functional execution routine responsible for advancing the clock cycle
     * @param messages a variable array of generic {@link List} instances to monitor for message arrival
     */
    static <T> void waitForMessages(Runnable stepOver, List<T>... messages) {
        int[] n = Arrays.stream(messages)
                .mapToInt(List::size)
                .toArray();
        do {
            stepOver.run();
        } while (IntStream.range(0, messages.length).allMatch(i ->
                messages[i].size() <= n[i]));
    }

    class ArgumentJsonParser {
        public static <T> Predicate<Tuple2<T, String>> all() {
            return x -> true;
        }

        public static Function<Stream<Tuple2<Point, String>>, Stream<Object[]>> allIndicesByValue(GridTopology topology, String regEx) {
            Predicate<String> p = Pattern.compile(regEx).asMatchPredicate();
            return stream -> mapToIndex(topology, stream)
                    .map(t ->
                            new Object[]{t.v1(), p.test(t.v2())});
        }

        public static Function<Stream<Tuple2<Point, String>>, Stream<Object[]>> allPointsOfValue(GridTopology topology, String regEx) {
            Predicate<String> p = Pattern.compile(regEx).asMatchPredicate();
            return stream -> mapToPoint(topology, stream)
                    .filter(t -> p.test(t.v2()))
                    .map(t -> new Object[]{t.v1()});
        }

        public static Function<Stream<Tuple2<Point, String>>, Stream<Object>> anyPointOfValue(GridTopology topology, String regex) {
            Predicate<String> p = Pattern.compile(regex).asMatchPredicate();
            return stream -> Stream.of(mapToPoint(topology, stream)
                    .filter(t -> p.test(t.v2()))
                    .findAny()
                    .map(Tuple2::v1)
                    .orElse(null));
        }

        public static Stream<Tuple2<Integer, String>> mapToIndex(GridTopology topology, Stream<Tuple2<Point, String>> stream) {
            return stream
                    .filter(t -> t.v1().x >= 0 && t.v1().x < topology.width()
                            && t.v1().y >= 0 && t.v1().y < topology.height())
                    .map(t -> t.v1(t.v1().x + t.v1().y * topology.width()));
        }

        public static Stream<Tuple2<Point2D.Float, String>> mapToPoint(GridTopology topology, Stream<Tuple2<Point, String>> stream) {
            return stream
                    .filter(t -> t.v1().x >= 0 && t.v1().x < topology.width()
                            && t.v1().y >= 0 && t.v1().y < topology.height())
                    .map(t -> t.v1(topology.location(t.v1().x + t.v1().y * topology.width())));
        }

        private final JsonNode root;
        private final List<Function<Locator, Object[][]>> fieldParsers;

        public ArgumentJsonParser(JsonNode root) {
            this.root = root;
            this.fieldParsers = new ArrayList<>();
        }

        public <T> ArgumentJsonParser add(String key, BiFunction<Locator, JsonNode, T> func) {
            fieldParsers.add(locator -> {
                Locator fieldLocator = locator.path(key);
                JsonNode node = fieldLocator.getNode(root);
                if (node.isMissingNode()) {
                    throw new IllegalArgumentException(format("Missing node %s", fieldLocator));
                }
                return new Object[][]{{func.apply(fieldLocator, root)}};
            });
            return this;
        }

        public <T> ArgumentJsonParser add(String key, Function<JsonNode, T> func) {
            fieldParsers.add(locator -> {
                Locator fieldLocator = locator.path(key);
                JsonNode node = fieldLocator.getNode(root);
                if (node.isMissingNode()) {
                    throw new IllegalArgumentException(format("Missing node %s", fieldLocator));
                }
                return new Object[][]{{func.apply(node)}};
            });
            return this;
        }

        public ArgumentJsonParser addBoolean(String key) {
            fieldParsers.add(locator -> {
                Locator fieldLocator = locator.path(key);
                JsonNode node = fieldLocator.getNode(root);
                if (node.isMissingNode()) {
                    throw new IllegalArgumentException(format("Missing node %s", fieldLocator));
                }
                return new Object[][]{{node.asBoolean()}};
            });
            return this;
        }

        public ArgumentJsonParser addFloat(String key) {
            fieldParsers.add(locator -> {
                Locator fieldLocator = locator.path(key);
                JsonNode node = fieldLocator.getNode(root);
                if (node.isMissingNode()) {
                    throw new IllegalArgumentException(format("Missing node %s", fieldLocator));
                }
                return new Object[][]{{(float) node.asDouble()}};
            });
            return this;
        }

        public ArgumentJsonParser addInt(String key) {
            fieldParsers.add(locator -> {
                Locator fieldLocator = locator.path(key);
                JsonNode node = fieldLocator.getNode(root);
                if (node.isMissingNode()) {
                    throw new IllegalArgumentException(format("Missing node %s", fieldLocator));
                }
                return new Object[][]{{node.asInt()}};
            });
            return this;
        }

        public ArgumentJsonParser addMap(String key, Function<Stream<Tuple2<Point, String>>, Stream<Object>> processor) {
            fieldParsers.add(locator -> {
                Locator fieldLocator = locator.path(key);
                JsonNode node = fieldLocator.getNode(root);
                if (node.isMissingNode()) {
                    throw new IllegalArgumentException(format("Missing node %s", fieldLocator));
                }
                return new Object[][]{processor.apply(parseMap(node.asText()).stream())
                        .toArray(Object[]::new)};
            });
            return this;
        }

        public ArgumentJsonParser addPoint(String key) {
            return add(key, node -> new Point2D.Float(
                    (float) node.path("x").asDouble(),
                    (float) node.path("y").asDouble()
            ));
        }

        public ArgumentJsonParser addPoints(String key) {
            return add(key, (loc, root) ->
                    loc.elements(root)
                            .<Point2D>map(pLoc ->
                                    new Point2D.Float(
                                            (float) pLoc.path("x").getNode(root).asDouble(),
                                            (float) pLoc.path("y").getNode(root).asDouble()
                                    ))
                            .toList());
        }

        public ArgumentJsonParser addString(String key) {
            fieldParsers.add(locator -> {
                Locator fieldLocator = locator.path(key);
                JsonNode node = fieldLocator.getNode(root);
                if (node.isMissingNode()) {
                    throw new IllegalArgumentException(format("Missing node %s", fieldLocator));
                }
                return new Object[][]{{node.asText()}};
            });
            return this;
        }

        public ArgumentJsonParser forEachCell(String key,
                                              Function<Stream<Tuple2<Point, String>>, Stream<Object[]>> processor) {
            fieldParsers.add(locator -> {
                Locator fieldLocator = locator.path(key);
                JsonNode node = fieldLocator.getNode(root);
                if (node.isMissingNode()) {
                    throw new IllegalArgumentException(format("Missing node %s", fieldLocator));
                }
                return processor.apply(parseMap(node.asText()).stream())
                        .toArray(Object[][]::new);
            });
            return this;
        }

        public Stream<Arguments> parse() {
            return Locator.root().elements(root)
                    .flatMap(itemLocator -> {
                        // Generate all values
                        List<Object[][]> values = fieldParsers.stream().map(
                                parser -> parser.apply(itemLocator)
                        ).toList();
                        return new ArgumentsTraverse(values).traverse();
                    });
        }

        static class ArgumentsTraverse {
            private final Stream.Builder<Arguments> builder;
            private final List<Object[][]> data;
            private final Object[] args;

            ArgumentsTraverse(List<Object[][]> data) {
                this.data = data;
                this.builder = Stream.builder();
                if (data.stream().anyMatch(args -> args.length == 0)) {
                    throw new IllegalArgumentException(format("Missing data for fields %s",
                            Arrays.toString(zipWithIndex(data)
                                    .filter(t -> t.v2().length == 0)
                                    .mapToInt(Tuple2::v1)
                                    .toArray())
                    ));
                }
                int noArgs = data.stream().mapToInt(args -> args.length > 0 ? args[0].length : 0).sum();
                this.args = new Object[noArgs];
            }

            public Stream<Arguments> traverse() {
                traverse(0, 0);
                return builder.build();
            }

            private void traverse(int index, int offset) {
                if (index >= data.size()) {
                    builder.add(Arguments.of(Arrays.copyOf(args, args.length)));
                } else {
                    Object[][] partialArgs = data.get(index);
                    for (Object[] partialArg : partialArgs) {
                        System.arraycopy(partialArg, 0, args, offset, partialArg.length);
                        traverse(index + 1, offset + partialArg.length);
                    }
                }
            }
        }
    }
}
