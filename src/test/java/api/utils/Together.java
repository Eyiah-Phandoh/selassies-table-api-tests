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
import java.util.concurrent.TimeoutException;

/** Runs several actions at the same moment. */
public final class Together {

    /**
     * How often to repeat a test for a race. The unsafe moment is so short that one attempt noticed a missing lock
     * only about one time in four. Twenty attempts miss it less than one time in a hundred.
     */
    public static final int ROUNDS = 20;

    private static final int TIMEOUT_SECONDS = 30;

    private Together() {
    }

    /** Runs several copies of one action, all at the same moment. */
    public static <T> List<T> runCopies(String description, int copies, Callable<T> action) throws Exception {
        return run(description, Collections.nCopies(copies, action));
    }

    /**
     * Runs each action once. The results are in the order of the actions.
     *
     * @param description what the actions do, for the message if one of them hangs
     */
    public static <T> List<T> run(String description, List<Callable<T>> actions) throws Exception {
        CountDownLatch ready = new CountDownLatch(actions.size());
        ExecutorService threads = Executors.newFixedThreadPool(actions.size());
        try {
            List<Future<T>> results = actions.stream().map(action -> threads.submit(() -> {
                ready.countDown();
                ready.await();
                return action.call();
            })).toList();
            List<T> values = new ArrayList<>();
            for (Future<T> result : results) {
                try {
                    values.add(result.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
                } catch (TimeoutException e) {
                    throw new AssertionError("%s: request %d of %d did not finish within %d seconds"
                            .formatted(description, values.size() + 1, actions.size(), TIMEOUT_SECONDS), e);
                }
            }
            return values;
        } finally {
            // Not close(), which would wait for an action that hangs.
            threads.shutdownNow();
        }
    }
}
