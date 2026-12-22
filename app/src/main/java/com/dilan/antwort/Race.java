package com.dilan.antwort;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** පළවෙනි එක පරක්කු නම් දෙවෙනි එකත් එක්කම පටන් ගන්නවා. මුලින්ම හරි උත්තරයක් දුන්න එක දිනනවා. */
final class Race {
    private Race() {}

    static <T> T run(List<Callable<T>> tries, long patience, long limit, ExecutorService pool, List<Throwable> errors)
            throws InterruptedException {
        ExecutorCompletionService<T> done = new ExecutorCompletionService<>(pool);
        List<Future<T>> all = new ArrayList<>();
        long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(limit);
        int next = 0, running = 0;
        boolean start = true;
        try {
            while (true) {
                if (start && next < tries.size()) {
                    all.add(done.submit(tries.get(next++)));
                    running++;
                }
                if (running == 0) return null;
                long left = TimeUnit.NANOSECONDS.toMillis(end - System.nanoTime());
                if (left <= 0) return null;
                Future<T> f = done.poll(next < tries.size() ? Math.min(patience, left) : left, TimeUnit.MILLISECONDS);
                start = true;   // පරක්කුයි හෝ වැරදුණා: ඊළඟ එක
                if (f == null) continue;
                running--;
                try {
                    T v = f.get();
                    if (v != null) return v;
                } catch (ExecutionException e) {
                    errors.add(e.getCause());
                }
            }
        } finally {
            for (Future<T> f : all) f.cancel(true);
        }
    }
}
