# Java Concurrency & Thread Synchronization Notes

This document breaks down every concurrency concept, mechanism, and design pattern illustrated in `basics.java`.

---

## 1. Thread Creation & Lifecycle Management

### Extending `Thread`
* **Concept:** Subclassing `java.lang.Thread` allows you to define a unit of concurrent execution by overriding its `run()` method.
* **Execution Entry Point (`@Override public void run()`):** Contains the code that executes in the separate thread of control.
  * *Important:* Calling `thread.run()` directly runs the code synchronously on the **current** thread. You must call `thread.start()` to spawn a new OS/JVM thread.

### Thread Lifecycle Control
* **`threads[i].start()`:**
  * Allocates a separate call stack in the JVM.
  * Transitions the thread state from `NEW` to `RUNNABLE`, making it eligible for scheduling by the JVM/OS thread scheduler.
* **`threads[i].join()`:**
  * Blocks the calling thread (`main`) until the target thread (`threads[i]`) finishes executing and enters the `TERMINATED` state.
  * **Purpose in code:** Ensures `System.out.println(...)` executes only *after* all 10 worker threads have completed their work.
  * Throws `InterruptedException` (a checked exception), requiring a `try-catch` block.

---

## 2. Shared State & Race Conditions (`RaceConditionThread`)

```java
class RaceConditionThread extends Thread {
    @Override
    public void run() {
        for (int i = 0; i < 1000; i++) {
            basics.count++;
        }
    }
}
```

### Key Concepts
* **Shared Mutable State (`static int count = 0`):** Because `count` is `static`, it belongs to the class (`basics`) and resides in shared memory (Metaspace/Heap), making it accessible to all threads simultaneously.
* **Non-Atomic Operations (`basics.count++`):** Although written as a single statement, `count++` compiles into three separate bytecode instructions:
  1. **Read** the current value of `count` from memory into a CPU register/local stack.
  2. **Modify** (add `1` to) the value.
  3. **Write** the new value back to memory.
* **Race Condition (Lost Update Anomaly):** When multiple threads interleave these three steps without coordination, one thread overwrites another thread's increment.
  * **Expected Result:** $10 \text{ threads} \times 1,000 \text{ increments} = 10,000$.
  * **Actual Result:** A non-deterministic number $\le 10,000$.
* **Memory Visibility:** Without synchronization (`volatile`, `synchronized`, or `java.util.concurrent` constructs), threads may cache `count` in CPU registers/L1 caches, meaning updates made by one thread are not immediately visible to others (governed by the **Java Memory Model**).

---

## 3. Mutual Exclusion via Binary Semaphore (`SemaphoreThread`)

```java
final static Semaphore flip = new Semaphore(1);
```

### Key Concepts
* **Counting / Binary Semaphore:** `new Semaphore(1)` initializes a semaphore with **1 permit**, acting as a mutual exclusion lock (mutex).
* **`basics.flip.acquire()`:**
  * Acquires a permit, decrementing the available permits from `1` to `0`.
  * If `0` permits are available, the calling thread blocks (enters `WAITING` state) until another thread calls `release()`.
* **`basics.flip.release()`:**
  * Returns a permit, incrementing available permits back to `1` and waking a waiting thread.
* **The `try-finally` Idiom:** Placing `release()` inside a `finally` block guarantees that the permit is always returned even if an exception occurs inside the critical section—preventing permanent **deadlocks**.
* **Coarse-Grained Locking:** `acquire()` is placed *outside* the `for` loop. Each thread locks the entire 1,000-iteration loop at once, executing all 1,000 increments uninterrupted before yielding to the next thread.
* **No Thread Ownership:** Unlike `synchronized`, a `Semaphore` does not track which thread acquired a permit; any thread can call `release()`.

---

## 4. Intrinsic Locks & Monitor Synchronization (`SynchronizedThread`)

```java
final static Object finalLock = new Object();
```

### Key Concepts
* **Intrinsic Locks (Monitors):** Every Java object has an associated internal lock called a *monitor*.
* **Dedicated Private/Final Lock Object:**
  * Locking on a dedicated `Object` (`finalLock`) instead of `basics.class` or `this` encapsulates the locking mechanism so unrelated external code cannot accidentally acquire the same lock and cause contention or deadlocks.
  * Marking the lock reference **`final`** ensures the reference itself cannot be reassigned (e.g., `finalLock = new Object()`), which would otherwise break mutual exclusion by causing threads to lock on different objects.
* **`synchronized (basics.finalLock)` Guarantees:**
  1. **Mutual Exclusion:** Only one thread can execute inside the `synchronized` block for `finalLock` at any given moment.
  2. **Happens-Before Memory Visibility:** Releasing a monitor *happens-before* every subsequent acquisition of that same monitor, forcing CPU caches to flush updates to main memory.
* **Fine-Grained Locking:** The `synchronized` block is inside the `for` loop. Threads acquire and release the lock 1,000 times each. This allows finer interleaving between threads compared to `SemaphoreThread`, at the cost of higher lock acquisition/release overhead.

---

## 5. Lock-Free Concurrency via Atomic Variables (`AtomicIntegerThread`)

```java
static final AtomicInteger counter = new AtomicInteger();
```

### Key Concepts
* **`AtomicInteger`:** A thread-safe wrapper around a primitive `int` (initialized to `0` by default) from `java.util.concurrent.atomic`.
* **Compare-And-Swap (CAS):**
  * Instead of blocking threads using OS-level locks (pessimistic locking), `AtomicInteger` uses hardware-level **CAS** instructions (optimistic concurrency).
  * A CAS operation checks whether the memory location still holds the expected value; if so, it atomically updates it to the new value. If another thread modified it in the meantime, the operation retries in a tight spin-loop until it succeeds.
* **`basics.counter.addAndGet(1000)`:** Atomically adds `1000` to the current value and returns the updated sum in a single thread-safe step (avoiding the need for a 1,000-iteration loop).
* **Performance & Scalability:** Eliminates thread suspension, context-switching overhead, and deadlock risks, making it significantly faster under low-to-moderate contention.

---

## 6. Summary Comparison Table

| Mechanism | Class / Construct | Locking Strategy | Thread Blocking? | Granularity in Code | Key Trade-off |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Unprotected** | `static int` | None | No | N/A | Fast, but suffers from **race conditions** & stale reads. |
| **Semaphore** | `Semaphore(1)` | Explicit Permit | Yes (`WAITING`) | Coarse (outside loop) | Flexible (supports $>1$ permits, non-owner release), requires manual `finally` release. |
| **Synchronized** | `synchronized (obj)` | Intrinsic Monitor | Yes (`BLOCKED`) | Fine (inside loop) | Built into language syntax, automatic release, higher context-switch overhead if contended. |
| **Atomic** | `AtomicInteger` | Lock-Free (CAS) | No (Spin-retry) | Single atomic call | Highest throughput, immune to deadlocks, best for single-variable state updates. |

---

## 7. Minor Observations & Best Practices in the Snippet
1. **State Reset Between Runs:** Because `count` and `counter` are `static`, calling multiple `countModifier*()` methods sequentially in `main()` without resetting `count = 0` will accumulate values across runs.
2. **Exception Handling:** In `countModifierSemaphore()`, `countModifierSynchronized()`, and `countModifierAtomicInteger()`, the `catch (Exception e)` block prints `"Done!"` instead of logging the actual `InterruptedException` (`e.printStackTrace()`), which can mask real thread interruption issues.
3. **Runnable vs. Thread:** In production Java code, implementing `Runnable` (or submitting tasks to an `ExecutorService`) is preferred over extending `Thread`, as it decouples the task logic from the thread execution mechanism and preserves single inheritance.
