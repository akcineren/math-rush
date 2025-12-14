# Math Rush: Concurrent Multiplayer Game

## Project Overview

**Math Rush** is a real-time multiplayer math battle royale game where players compete to answer math questions fastest. Wrong answers or timeouts eliminate players.

**Architecture:**

- **Backend**: Java WebSocket server (Jetty)
- **Frontend**: Android mobile app (Kotlin)
- **Communication**: Real-time WebSocket protocol

---

## Custom Concurrency Primitives

### 1. CustomLock (Reentrant Spinlock)

A **reentrant mutual exclusion lock** built from atomic primitives.

```java
public class CustomLock {
    private final AtomicBoolean locked = new AtomicBoolean(false);
    private final AtomicReference<Thread> owner = new AtomicReference<>(null);
    private volatile int holdCount = 0;
}
```

**Key Features:**

- **Spinlock**: Uses `compareAndSet()` for lock-free acquisition
- **Reentrant**: Same thread can acquire lock multiple times (tracks `holdCount`)
- **Owner tracking**: Only the owning thread can unlock

**Lock Acquisition:**

```java
public void lock() {
    // If already owner, just increment hold count (reentrant)
    if (owner.get() == currentThread) {
        holdCount++;
        return;
    }
    // Spin until lock acquired via CAS
    while (!locked.compareAndSet(false, true)) {
        Thread.yield();  // Give other threads a chance
    }
    owner.set(currentThread);
    holdCount = 1;
}
```

**Why Spinlock?**

- Low latency for short critical sections
- No kernel involvement (pure user-space)
- Ideal for game state updates (microsecond operations)

---

### 2. CustomBarrier (Synchronization Barrier)

A **cyclic barrier** that synchronizes N threads at a rendezvous point.

```java
public class CustomBarrier {
    private final int parties;           // Number of threads to wait for
    private final AtomicInteger count;   // Threads remaining
    private final AtomicInteger generation; // Barrier cycle
    private final CustomLock lock;
}
```

**How It Works:**

1. Each thread calls `await()` and decrements counter
2. Last thread (count → 0) resets barrier and advances generation
3. Other threads spin-wait until generation changes

```java
public int await() {
    int arrivalIndex = count.decrementAndGet();

    if (arrivalIndex == 0) {
        // Last thread: reset barrier, wake others
        count.set(parties);
        generation.incrementAndGet();
        return 0;
    } else {
        // Wait for generation to change
        while (generation.get() == currentGeneration) {
            Thread.sleep(10);
        }
        return arrivalIndex;
    }
}
```

**Use Case in Math Rush:**

- Synchronizes game start across all players
- All players receive first question at exact same time
- Ensures fairness in competitive timing

---

### 3. CustomAtomicInteger

Wrapper around `AtomicInteger` providing **lock-free** integer operations.

```java
public class CustomAtomicInteger {
    private final AtomicInteger value;

    public boolean compareAndSet(int expect, int update);
    public int incrementAndGet();
    public int decrementAndGet();
}
```

**Used for:** Active player count tracking without locks.

---

## Concurrency in GameSession

The `GameSession` class manages game state with thread-safe operations:

```java
public class GameSession {
    private final CustomLock sessionLock = new CustomLock();
    private final CustomAtomicInteger activePlayers = new CustomAtomicInteger(0);
    private CustomBarrier gameStartBarrier;
    private final Map<String, Player> players = new ConcurrentHashMap<>();
}
```

**Thread-Safe Patterns Used:**

| Operation          | Mechanism                            |
| ------------------ | ------------------------------------ |
| Add/Remove Player  | `CustomLock` guards critical section |
| Track Active Count | `CustomAtomicInteger` (lock-free)    |
| Game Start Sync    | `CustomBarrier` (N-way rendezvous)   |
| Answer Storage     | `ConcurrentHashMap.putIfAbsent()`    |
| State Variables    | `volatile` for visibility            |

---

## Lock Usage Pattern

Every state-modifying method follows this pattern:

```java
public boolean addPlayer(Player player) {
    sessionLock.lock();
    try {
        // Critical section: check state, modify players
        if (state != GameState.WAITING) return false;
        players.put(player.getPlayerId(), player);
        activePlayers.incrementAndGet();
        return true;
    } finally {
        sessionLock.unlock();  // Always release
    }
}
```

---

## Why Custom Implementations?

| Built-in        | Custom                | Reason                                               |
| --------------- | --------------------- | ---------------------------------------------------- |
| `ReentrantLock` | `CustomLock`          | Educational: demonstrates CAS-based locking          |
| `CyclicBarrier` | `CustomBarrier`       | Educational: shows barrier synchronization internals |
| `AtomicInteger` | `CustomAtomicInteger` | Wrapper for consistent API                           |

---

## Concurrency Challenges Solved

1. **Race Conditions**: Lock protects player list and game state
2. **Duplicate Answers**: `putIfAbsent()` ensures one answer per player
3. **Fair Game Start**: Barrier ensures simultaneous question delivery
4. **Memory Visibility**: `volatile` ensures threads see latest state

---

## Summary

- **CustomLock**: Reentrant spinlock using `AtomicBoolean` + CAS
- **CustomBarrier**: N-way thread synchronization using generation counting
- **CustomAtomicInteger**: Lock-free counter for active player tracking
- **Design Goal**: Thread-safe multiplayer game with fair, real-time gameplay
