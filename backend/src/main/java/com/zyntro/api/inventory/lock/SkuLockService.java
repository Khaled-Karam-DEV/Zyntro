package com.zyntro.api.inventory.lock;

import java.util.Collection;

public interface SkuLockService {

    interface LockHandle extends AutoCloseable {
        @Override
        void close();
    }

    LockHandle acquireSortedLocks(Collection<String> skus);
}
