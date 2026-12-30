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

package org.mmarini;

import org.hamcrest.CustomMatcher;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.util.Optional;

import static java.lang.Math.abs;
import static java.lang.String.format;
import static java.util.Objects.requireNonNull;
import static org.hamcrest.Matchers.equalTo;
import static org.mmarini.wheelly.utils.Utils.MM;

public interface Matchers {

    static Matcher<Angle> angleCloseTo(Angle expected, float range) {
        return angleCloseTo(expected, Angle.fromDeg(range));
    }

    static Matcher<Angle> angleCloseTo(Angle expected) {
        return angleCloseTo(expected, Angle.fromDeg(1));
    }

    static Matcher<Angle> angleCloseTo(int expected) {
        return angleCloseTo(Angle.fromDeg(expected));
    }

    static Matcher<Angle> angleCloseTo(int expected, int range) {
        return angleCloseTo(Angle.fromDeg(expected), Angle.fromDeg(range));
    }

    static Matcher<Angle> angleCloseTo(Angle expected, Angle range) {
        requireNonNull(expected);
        return new CustomMatcher<>(format("Angle close to %d DEG within +- %d DEG",
                expected.toIntDeg(),
                range.toIntDeg())) {
            @Override
            public void describeMismatch(Object item, Description description) {
                if (item instanceof Angle complex) {
                    Angle da = complex.sub(expected).abs();
                    description.appendText("angle ")
                            .appendValue(complex.toIntDeg())
                            .appendText(" DEG differs from ")
                            .appendValue(expected.toIntDeg())
                            .appendText(" DEG by ")
                            .appendValue(da.toIntDeg())
                            .appendText(" DEG (more then ")
                            .appendValue(range.toIntDeg())
                            .appendText(")");
                } else {
                    super.describeMismatch(item, description);
                }
            }

            @Override
            public boolean matches(Object o) {
                if (!(o instanceof Angle complex)) return false;
                return complex.isCloseTo(expected, range);
            }
        };
    }

    static Matcher<Float> closeTo(float expected, float range) {
        requireNonNull(expected);
        return new CustomMatcher<>(format("Value close to %f within +- %f DEG",
                expected,
                range)) {
            @Override
            public void describeMismatch(Object item, Description description) {
                if (item instanceof Float complex) {
                    description.appendText("value ")
                            .appendValue(complex)
                            .appendText(" differs from ")
                            .appendValue(expected)
                            .appendText(" by ")
                            .appendValue(complex - expected)
                            .appendText(" (more then ")
                            .appendValue(range)
                            .appendText(")");
                } else {
                    super.describeMismatch(item, description);
                }
            }

            @Override
            public boolean matches(Object o) {
                if (!(o instanceof Float complex)) return false;
                return abs(expected - complex) <= range;
            }
        };
    }

    static <T> Matcher<Optional<T>> emptyOptional() {
        return equalTo(Optional.empty());
    }

    static <T> Matcher<Optional<? extends T>> optionalOf(T exp) {
        return optionalOf(equalTo(exp));
    }

    static <T> Matcher<Optional<? extends T>> optionalOf(Matcher<? extends T> exp) {
        requireNonNull(exp);
        return new CustomMatcher<>(format("Optional containing  %s",
                exp)) {
            @Override
            public void describeMismatch(Object item, Description description) {
                if (item instanceof Optional<?> o && o.isPresent()) {
                    super.describeMismatch(item, description);
                } else {
                    exp.describeMismatch(item, description);
                }
            }

            @Override
            public boolean matches(Object o) {
                return o instanceof Optional<?> opt
                        && opt.isPresent()
                        && exp.matches(opt.orElseThrow());
            }
        };
    }

    static Matcher<Point2D> pointCloseTo(float x, float y, float epsilon) {
        return pointCloseTo(new Point2D.Double(x, y), epsilon);
    }

    static Matcher<Point2D> pointCloseTo(Point2D expected) {
        return pointCloseTo(expected, MM);
    }

    static Matcher<Point2D> pointCloseTo(Point2D expected, float epsilon) {
        requireNonNull(expected);
        return new CustomMatcher<>(format("Point close to %s within +- %f",
                expected,
                epsilon)) {
            @Override
            public void describeMismatch(Object item, Description description) {
                if (item instanceof Point2D) {
                    float distance = (float) expected.distance((Point2D) item);
                    description.appendText("distance between ")
                            .appendValue(item)
                            .appendText(" and ")
                            .appendValue(expected)
                            .appendText(" is ")
                            .appendValue(distance);
                } else {
                    super.describeMismatch(item, description);
                }
            }

            @Override
            public boolean matches(Object o) {
                if (!(o instanceof Point2D)) return false;
                float distance = (float) ((Point2D) o).distance(expected);
                return distance <= epsilon;
            }
        };
    }

    static <T1, T2> Matcher<Tuple2<? extends T1, ? extends T2>> tupleOf(Matcher<? extends T1> value1, Matcher<? extends T2> value2) {
        requireNonNull(value1);
        requireNonNull(value2);
        return new CustomMatcher<>(format("Tuple containing  %s, %s",
                value1, value2)) {
            @Override
            public boolean matches(Object o) {
                return o instanceof Tuple2<?, ?>(Object v1, Object v2)
                        && value1.matches(v1)
                        && value2.matches(v2);
            }
        };
    }
}