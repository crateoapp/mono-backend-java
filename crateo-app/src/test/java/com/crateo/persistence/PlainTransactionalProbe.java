package com.crateo.persistence;

import org.springframework.transaction.annotation.Transactional;

/**
 * Test-only bean that uses a plain {@code @Transactional}, which module code must never do. With one transaction
 * manager per module and none primary, calling it must fail instead of silently picking one module's database.
 */
public class PlainTransactionalProbe {

    /**
     * Does nothing inside a plain {@code @Transactional}; the call fails before the body runs.
     */
    @Transactional
    public void run() {
        /* The transaction interceptor fails first: there is no unique transaction manager. */
    }
}
