package com.parkingflow.parkingflow.fx;

import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/** Runs blocking work (HTTP, SOAP) off the JavaFX thread and delivers the result back on it. */
final class Async {
    private Async() { }

    static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        CompletableFuture.supplyAsync(() -> {
            try {
                return work.call();
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }).whenComplete((value, error) -> Platform.runLater(() -> {
            if (error != null) {
                onError.accept(error.getCause() != null ? error.getCause() : error);
            } else {
                onSuccess.accept(value);
            }
        }));
    }
}
