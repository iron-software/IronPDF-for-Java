package com.ironsoftware.ironpdf.internal.staticapi;


import io.grpc.stub.StreamObserver;

import java.util.List;

final class Utils_ReceivingCustomStreamObserver<T> implements StreamObserver<T> {

    private final Utils_ResponseLatch latch;
    private final List<T> results;

    Utils_ReceivingCustomStreamObserver(Utils_ResponseLatch latch, List<T> results) {
        this.latch = latch;
        this.results = results;
    }

    @Override
    public void onNext(T obj) {
        results.add(obj);
    }

    @Override
    public void onError(Throwable throwable) {
        // This runs on a gRPC thread, so an exception here would not reach the caller.
        latch.fail(throwable);
    }

    @Override
    public void onCompleted() {
        latch.countDown();
    }


}