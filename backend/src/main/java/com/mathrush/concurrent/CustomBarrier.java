package com.mathrush.concurrent;

import java.util.concurrent.atomic.AtomicInteger;


public class CustomBarrier {
    private final int parties;
    private final AtomicInteger count;
    private final AtomicInteger generation;
    private final CustomLock lock = new CustomLock();

    public CustomBarrier(int parties) {
        if (parties <= 0) {
            throw new IllegalArgumentException("Parties must be positive");
        }
        this.parties = parties;
        this.count = new AtomicInteger(parties);
        this.generation = new AtomicInteger(0);
    }

    public int await() throws InterruptedException {
        lock.lock();
        try {
            int currentGeneration = generation.get();
            int arrivalIndex = count.decrementAndGet();
            
            if (arrivalIndex == 0) {
                // Last thread to arrive - reset barrier and wake others
                count.set(parties);
                generation.incrementAndGet();
                lock.unlock();
                return 0; // Return 0 for the last thread
            } else {
                // Not the last thread - wait for generation to change
                while (generation.get() == currentGeneration) {
                    lock.unlock();
                    Thread.sleep(10);
                    lock.lock();
                }
                // Return arrival index (parties-1 for first, 1 for second-to-last)
                return arrivalIndex;
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }


    public int getParties() {
        return parties;
    }

    public int getNumberWaiting() {
        return parties - count.get();
    }
}

