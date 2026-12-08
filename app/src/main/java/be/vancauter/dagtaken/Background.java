package be.vancauter.dagtaken;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Eén achtergrondthread, zodat lezen en afvinken altijd netjes na elkaar gebeuren. */
final class Background {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    private Background() {}

    static void run(Runnable r) {
        EXEC.execute(r);
    }
}
