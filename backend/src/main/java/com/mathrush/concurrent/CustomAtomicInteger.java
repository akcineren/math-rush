package com.mathrush.concurrent;

import java.util.concurrent.atomic.AtomicInteger;


public class CustomAtomicInteger {
    private final AtomicInteger value;

    public CustomAtomicInteger() {
        this.value = new AtomicInteger(0);
    }

    public CustomAtomicInteger(int initialValue) {
        this.value = new AtomicInteger(initialValue);
    }

    public int get() {
        return value.get();
    }

    public void set(int newValue) {
        value.set(newValue);
    }

    public boolean compareAndSet(int expect, int update) {
        return value.compareAndSet(expect, update);
    }

    public int getAndIncrement() {
        return value.getAndIncrement();
    }

    public int getAndDecrement() {
        return value.getAndDecrement();
    }

    public int getAndAdd(int delta) {
        return value.getAndAdd(delta);
    }

    public int incrementAndGet() {
        return value.incrementAndGet();
    }

    public int decrementAndGet() {
        return value.decrementAndGet();
    }
}

