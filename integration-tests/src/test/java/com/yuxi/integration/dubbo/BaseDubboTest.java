package com.yuxi.integration.dubbo;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base class for Dubbo-based integration tests
 * Use this for direct service invocation tests via Dubbo RPC
 */
@SpringBootTest
@ActiveProfiles("test")
public abstract class BaseDubboTest {
    
    /**
     * Default timeout for Dubbo operations (30 seconds)
     */
    protected static final int DEFAULT_TIMEOUT = 30000;
    
    /**
     * Wait for async operations with timeout
     */
    protected void waitForAsync(Runnable check, int maxAttempts, long delayMs) {
        for (int i = 0; i < maxAttempts; i++) {
            try {
                check.run();
                return;
            } catch (AssertionError e) {
                if (i == maxAttempts - 1) {
                    throw e;
                }
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted", ie);
                }
            }
        }
    }
}
