package com.ironsoftware.ironpdf.internal.staticapi;

import java.util.concurrent.CountDownLatch;

/**
 * Opens when the answer of IronPdfEngine is complete or when the call fails, and keeps the error of a failed call.
 */
final class Utils_ResponseLatch extends CountDownLatch {

    private volatile Throwable error;

    Utils_ResponseLatch() {
        super(1);
    }

    /** Ends the wait at once. {@link Utils_Util#waitAndCheck} then throws with this error as the cause. */
    void fail(Throwable error) {
        this.error = error;
        countDown();
    }

    /** @return the error of the failed call, or {@code null} */
    Throwable getError() {
        return error;
    }
}
