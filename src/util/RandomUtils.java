package util;

import java.util.Random;

/**
 * Created by dindar.oz on 9/29/2017.
 *
 * Shared random number generator. The match engine seeds it at the start of every match
 * (see the --seed option), so code that uses it can be replayed exactly.
 */
public class RandomUtils {
    private static final Random rng = new Random();

    public static void setSeed(long seed) {
        rng.setSeed(seed);
    }

    public static Random generator() {
        return rng;
    }

    /** Uniform random number in [-1, 1). */
    public static double randomBinomial()
    {
        return  -1 + rng.nextDouble()*2;
    }

    public static int nextInt(int size) {
        return rng.nextInt(size);
    }


    public static double nextDouble() {
        return rng.nextDouble();
    }

    public static boolean nextBoolean(double p) {
        return (nextDouble()<=p);
    }
}
