package com.mathrush.concurrent;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class CustomLock {
    private final AtomicBoolean locked = new AtomicBoolean(false);
    private final AtomicReference<Thread> owner = new AtomicReference<>(null);
    private volatile int holdCount = 0;

    public void lock() {
        Thread currentThread = Thread.currentThread();
        
        if (owner.get() == currentThread) {
            synchronized (this) {
                holdCount++;
            }
            return;
        }

        while (!tryLock()) {
            Thread.yield();
        }
    }

    public boolean tryLock() {
        Thread currentThread = Thread.currentThread();
        
        if (owner.get() == currentThread) {
            synchronized (this) {
                holdCount++;
            }
            return true;
        }
        
        if (locked.compareAndSet(false, true)) {
            synchronized (this) {
                owner.set(currentThread);
                holdCount = 1;
            }
            return true;
        }
        
        return false;
    }

    public void unlock() {
        Thread currentThread = Thread.currentThread();
        
        synchronized (this) {
            if (owner.get() != currentThread) {
                throw new IllegalMonitorStateException("Thread does not own this lock");
            }
            
            holdCount--;
            
            if (holdCount == 0) {
                owner.set(null);
                locked.set(false);
            }
        }
    }

    public boolean isLocked() {
        return locked.get();
    }

    public boolean isHeldByCurrentThread() {
        return owner.get() == Thread.currentThread();
    }
}

