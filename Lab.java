import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class Lab14 {

    static final boolean ENABLE_DEADLOCK = false; 

    public static void main(String[] args) throws InterruptedException, ExecutionException {
        System.out.println("=== ПОЧАТОК ЛАБОРАТОРНОЇ РОБОТИ ===\n");

        // ---------------- ЗАВДАННЯ 1: Розпаралелювання
        System.out.println("--- 1. Обробка масиву (ExecutorService) ---");
        int[] data = new int[2_000_000]; // Великий масив
        Random rand = new Random();
        for (int i = 0; i < data.length; i++) data[i] = rand.nextInt(10);

        long start = System.currentTimeMillis();
        long sumParallel = parallelSum(data);
        long end = System.currentTimeMillis();
        
        System.out.println("Сума елементів: " + sumParallel);
        System.out.println("Час виконання: " + (end - start) + " мс");


        // ---------------- ЗАВДАННЯ 2 & 3: Race Condition та Виправлення
        System.out.println("\n--- 2 & 3. Стан гонки (Race Condition) та синхронізація ---");
        
        Counter badCounter = new Counter();
        runThreads(() -> badCounter.incrementUnsafe());
        System.out.println("Результат без синхронізації (Очікуємо 20000): " + badCounter.count + " (ПОМИЛКА!)");

        Counter goodCounter = new Counter();
        runThreads(() -> goodCounter.incrementSync());
        System.out.println("Результат з ReentrantLock (Очікуємо 20000): " + goodCounter.count + " (ОК)");

        AtomicInteger atomicCounter = new AtomicInteger(0);
        runThreads(atomicCounter::incrementAndGet);
        System.out.println("Результат з AtomicInteger (Очікуємо 20000): " + atomicCounter.get() + " (ОК)");


        // ---------------- ЗАВДАННЯ 4: Deadlock ----------------
        System.out.println("\n--- 4. Взаємне блокування (Deadlock) ---");
        if (ENABLE_DEADLOCK) {
            System.out.println("Запускаємо Deadlock... (Програма має зависнути)");
            demonstrateDeadlock();
        } else {
            System.out.println("Запуск виправленої версії (без Deadlock):");
            demonstrateDeadlockFix();
        }
        
        System.out.println("\n=== ЗАВЕРШЕНО УСПІШНО ===");
    }

    // --- МЕТОДИ ДЛЯ ЗАВДАННЯ 1 ---
    public static long parallelSum(int[] array) throws InterruptedException, ExecutionException {
        int threads = 4; 
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        List<Callable<Long>> tasks = new ArrayList<>();
        int chunkSize = array.length / threads;

        for (int i = 0; i < threads; i++) {
            final int startIdx = i * chunkSize;
            final int endIdx = (i == threads - 1) ? array.length : (i + 1) * chunkSize;
            tasks.add(() -> {
                long sum = 0;
                for (int j = startIdx; j < endIdx; j++) sum += array[j];
                return sum;
            });
        }
        
        List<Future<Long>> results = executor.invokeAll(tasks);
        long totalSum = 0;
        for (Future<Long> f : results) totalSum += f.get();
        executor.shutdown();
        return totalSum;
    }

    // --- КЛАС ДЛЯ ЗАВДАННЯ 2 ---
    static class Counter {
        int count = 0;
        Lock lock = new ReentrantLock();

        void incrementUnsafe() {
            count++; // Небезпечно
        }

        void incrementSync() {
            lock.lock();
            try { count++; } finally { lock.unlock(); }
        }
    }

    static void runThreads(Runnable task) throws InterruptedException {
        Thread t1 = new Thread(() -> { for(int i=0; i<10000; i++) task.run(); });
        Thread t2 = new Thread(() -> { for(int i=0; i<10000; i++) task.run(); });
        t1.start(); t2.start();
        t1.join(); t2.join();
    }

    // --- МЕТОДИ ДЛЯ ЗАВДАННЯ 4
    static final Object Lock1 = new Object();
    static final Object Lock2 = new Object();

    static void demonstrateDeadlock() {
        Thread t1 = new Thread(() -> {
            synchronized (Lock1) {
                try { Thread.sleep(50); } catch (InterruptedException e) {}
                synchronized (Lock2) { System.out.println("Потік 1 успіх"); }
            }
        });
        Thread t2 = new Thread(() -> {
            synchronized (Lock2) {
                try { Thread.sleep(50); } catch (InterruptedException e) {}
                synchronized (Lock1) { System.out.println("Потік 2 успіх"); }
            }
        });
        t1.start(); t2.start();
        try { t1.join(); t2.join(); } catch (InterruptedException e) {}
    }

    static void demonstrateDeadlockFix() {
        Thread t1 = new Thread(() -> {
            synchronized (Lock1) {
                synchronized (Lock2) { System.out.println("Потік 1 пройшов (Fix)"); }
            }
        });
        Thread t2 = new Thread(() -> {
            synchronized (Lock1) { // Також спочатку Lock1
                synchronized (Lock2) { System.out.println("Потік 2 пройшов (Fix)"); }
            }
        });
        t1.start(); t2.start();
        try { t1.join(); t2.join(); } catch (InterruptedException e) {}
    }
}
