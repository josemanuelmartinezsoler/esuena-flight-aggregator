package com.esuena.ingestion.application;

import java.util.concurrent.locks.ReentrantLock;

// In-memory lock is enough with a single instance; with several replicas use a distributed lock (pg_advisory_lock/ShedLock).
public final class IngestionLock {

    private final ReentrantLock lock = new ReentrantLock();

    public boolean tryAcquire() {
        return lock.tryLock();
    }

    public void acquire() {
        lock.lock();
    }

    public void release() {
        lock.unlock();
    }

    public boolean isHeld() {
        return lock.isLocked();
    }
}
