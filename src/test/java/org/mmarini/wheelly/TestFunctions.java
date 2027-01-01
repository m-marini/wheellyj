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

import org.hamcrest.CustomMatcher;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.mmarini.wheelly.robots.WheellyMessage;
import org.nd4j.linalg.api.ndarray.INDArray;
import org.nd4j.linalg.factory.Nd4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static java.lang.String.format;
import static java.util.Objects.requireNonNull;

public interface TestFunctions {
    Logger logger = LoggerFactory.getLogger(TestFunctions.class);

    static Predicate<? super WheellyMessage> after(long time) {
        return msg -> msg.time() > time;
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

}
