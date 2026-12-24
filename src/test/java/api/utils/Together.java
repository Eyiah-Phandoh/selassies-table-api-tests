package api.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Runs several actions at the same moment. */
public final class Together {

    /**
     * How often to repeat a test for a race. The unsafe moment is so short that one attempt noticed a missing lock
     * only about one time in four. Twenty attempts miss it less than one time in a hundred.
     */
    public static final int ROUNDS = 20;

    private Together() {
    }

    /** Runs several copies of one action, all at the same moment. */
    public static <T> List<T> runCopies(int copies, Callable<T> action) throws Exception {
        return run(Collections.nCopies(copies, action));
    }

    /** Runs each action once. The results are in the order of the actions. */
    public static <T> List<T> run(List<Callable<T>> actions) throws Exception {
        CountDownLatch ready = new CountDownLatch(actions.size());
        try (ExecutorService threads = Executors.newFixedThreadPool(actions.size())) {
            List<Future<T>> results = actions.stream().map(action -> threads.submit(() -> {
                ready.countDown();
                ready.await();
                return action.call();
            })).toList();
            List<T> values = new ArrayList<>();
            for (Future<T> result : results) {
                values.add(result.get(30, TimeUnit.SECONDS));
            }
            return values;
        }
    }
}
