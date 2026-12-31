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

package org.mmarini.wheelly.utils;

import org.mmarini.Tuple2;

import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.util.Objects.requireNonNull;

/**
 *
 */
public class FuzzyFunctions {
    /**
     * Returns the intersaction of values
     *
     * @param values the values
     */
    public static float and(float... values) {
        float result = 1;
        for (float v : values) {
            result = min(result, v);
        }
        return result;
    }

    /**
     * Returns the trapezoidal function 0, 1, 1, 0
     *
     * @param x  the value
     * @param x0 lower zero value
     * @param x1 lower 1 value
     * @param x2 higher 1 value
     * @param x3 higher 0 value
     */
    public static float between(float x, float x0, float x1, float x2, float x3) {
        if (x0 >= x1) throw new IllegalArgumentException();
        if (x2 >= x3) throw new IllegalArgumentException();
        if (x0 >= x3) throw new IllegalArgumentException();
        float isPositive = positive(x - x0, x1 - x0);
        float isNegative = negative(x - x3, x3 - x2);
        return and(isPositive, isNegative);
    }

    /**
     * Returns the defuzzy value of weighted values
     *
     * @param defaultValue the default value
     * @param keys         the pairs of value and weight
     */
    public static float defuzzy(float defaultValue, float... keys) {
        requireNonNull(keys);
        if (keys.length < 2 || (keys.length % 2) != 0) {
            throw new IllegalArgumentException();
        }

        float weightSum = 0;
        float weightValueSum = 0;
        float maxWeight = 0;
        for (int i = 0; i < keys.length; i += 2) {
            float w = keys[i + 1];
            weightSum += w;
            weightValueSum += keys[i] * w;
            if (w > maxWeight) {
                maxWeight = w;
            }
        }

        float defaultWeight = 1 - maxWeight;
        float totWeight = defaultWeight + weightSum;

        float x = defaultWeight * defaultValue + weightValueSum;
        return x / totWeight;
    }

    /**
     * Returns the fuzzy level of negative
     *
     * @param x     the value
     * @param delta the fuzzy interval of negativity
     */
    public static float negative(float x, float delta) {
        return Math.clamp(-x / delta, 0, 1);
    }

    /**
     * Returns the negated value
     *
     * @param value the value
     */
    public static float not(float value) {
        return 1 - value;
    }

    /**
     * Returns the union of values
     *
     * @param values the values
     */
    public static float or(float... values) {
        float result = 0;
        for (float v : values) {
            result = max(result, v);
        }
        return result;
    }

    /**
     * Returns the fuzzy level of positive x
     *
     * @param x     the value
     * @param delta the fuzzy interval of positivity
     */
    public static float positive(float x, float delta) {
        return Math.clamp(x / delta, 0, 1);
    }

    interface Field<T> {
        T add(T a, T b);

        T identity();

        T inverse(T a);

        T mul(float a, T b);
    }

    static class Defuzzier<T> {
        private final Field<T> field;

        public Defuzzier(Field<T> field) {
            requireNonNull(field);
            this.field = field;
        }

        public T defuzzy(T v1, float a1, T v2, float a2) {
            requireNonNull(v1);
            requireNonNull(v2);
            return defuzzy(Tuple2.of(v1, a1), Tuple2.of(v2, a2));
        }

        public T defuzzy(Tuple2<T, Float>... values) {
            requireNonNull(values);
            if (values.length < 1) {
                throw new IllegalArgumentException();
            }
            T result = field.identity();
            float norm = 0;
            for (Tuple2<T, Float> t : values) {
                result = field.add(result, field.mul(t.v2(), t.v1()));
                norm += t.v2();
            }
            return field.mul(1 / norm, result);
        }

        public T defuzzy(T v1, float a1, T v2, float a2, T v3, float a3) {
            requireNonNull(v1);
            requireNonNull(v2);
            requireNonNull(v3);
            return defuzzy(Tuple2.of(v1, a1), Tuple2.of(v2, a2), Tuple2.of(v3, a3));
        }

        public T defuzzy(T v1, float a1, T v2, float a2, T v3, float a3, T v4, float a4) {
            requireNonNull(v1);
            requireNonNull(v2);
            requireNonNull(v3);
            requireNonNull(v4);
            return defuzzy(Tuple2.of(v1, a1), Tuple2.of(v2, a2), Tuple2.of(v3, a3), Tuple2.of(v4, a4));
        }
    }
}
