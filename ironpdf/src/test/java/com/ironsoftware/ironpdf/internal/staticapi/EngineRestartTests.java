package com.ironsoftware.ironpdf.internal.staticapi;

import com.ironsoftware.ironpdf.IronPdfEngineManager;
import com.ironsoftware.ironpdf.TestBase;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * A new engine starts only after the old one has ended, and a start that fails gives a clear error soon.
 */
public class EngineRestartTests extends TestBase {

    /** A process that ends some time after destroy(), or only after destroyForcibly(). */
    private static final class FakeProcess extends Process {
        private final long exitDelayMs;
        private volatile long exitAt = Long.MAX_VALUE;
        private volatile boolean killed;

        FakeProcess(long exitDelayMs) {
            this.exitDelayMs = exitDelayMs;
        }

        @Override
        public OutputStream getOutputStream() {
            return null;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(new byte[0]);
        }

        @Override
        public InputStream getErrorStream() {
            return new ByteArrayInputStream(new byte[0]);
        }

        @Override
        public int waitFor() throws InterruptedException {
            while (isAlive()) {
                Thread.sleep(10);
            }
            return exitValue();
        }

        /** Like Windows: the exit code is there before the process has ended. */
        @Override
        public boolean waitFor(long timeout, TimeUnit unit) {
            return true;
        }

        @Override
        public int exitValue() {
            if (!killed && System.currentTimeMillis() < exitAt) {
                throw new IllegalThreadStateException();
            }
            return 3;
        }

        @Override
        public void destroy() {
            if (exitDelayMs >= 0) {
                exitAt = System.currentTimeMillis() + exitDelayMs;
            }
        }

        @Override
        public Process destroyForcibly() {
            killed = true;
            return this;
        }
    }

    @Test
    public final void StopWaitsUntilTheProcessHasEnded() {
        FakeProcess process = new FakeProcess(300);
        Access.stopProcess(process, 5000, 1000);
        Assertions.assertFalse(process.isAlive());
        Assertions.assertFalse(process.killed);
    }

    @Test
    public final void StopKillsAProcessThatDoesNotEnd() {
        FakeProcess process = new FakeProcess(-1);
        Access.stopProcess(process, 200, 200);
        Assertions.assertTrue(process.killed);
    }

    /** On a busy computer a killed engine keeps its port for seconds, and the next engine could not start. */
    @Test
    public final void StopWaitsForAKilledProcessThatEndsSlowly() {
        FakeProcess process = new FakeProcess(2000);
        Access.stopProcess(process, 200, 10_000);
        Assertions.assertTrue(process.killed);
        Assertions.assertFalse(process.isAlive());
    }

    @Test
    public final void InterruptedStopKeepsTheInterrupt() {
        FakeProcess process = new FakeProcess(-1);
        Thread.currentThread().interrupt();
        Access.stopProcess(process, 5000, 1000);
        Assertions.assertTrue(Thread.interrupted());
        Assertions.assertTrue(process.killed);
    }

    @Test
    @Timeout(5)
    public final void StartStopsWaitingWhenTheProcessEnds() throws InterruptedException {
        FakeProcess ended = new FakeProcess(0);
        ended.destroy();
        Assertions.assertEquals(3, Access.waitForEngineStart(ended, new CountDownLatch(1), 60_000));
        Assertions.assertNull(Access.waitForEngineStart(ended, new CountDownLatch(0), 60_000));
        Assertions.assertNull(Access.waitForEngineStart(new FakeProcess(-1), new CountDownLatch(1), 300));
    }

    @Test
    public final void TheErrorIsFromTheEngineAndNotFromChrome() {
        Assertions.assertNull(Access.engineErrorCause("[1228/062146.478005:ERROR:gpu_init.cc(523)] Passthrough is not"));
        Assertions.assertNull(Access.engineErrorCause(""));
        Assertions.assertNull(Access.engineErrorCause(" ---> System.Net.Sockets.SocketException (98)"));
        Assertions.assertEquals("Unhandled exception. System.IO.IOException: Failed to bind",
                Access.engineErrorCause("Unhandled exception. System.IO.IOException: Failed to bind"));
        Assertions.assertEquals("ERROR: bad value", Access.engineErrorCause("ERROR: bad value"));
    }

    /** The garbage collector closes documents too, so this started an engine again after stopEngine(). */
    @Test
    @Timeout(60)
    public final void ClosingADocumentDoesNotStartAStoppedEngine() {
        InternalPdfDocument document = Render_Api.renderHtmlAsPdf("<p>x</p>");
        IronPdfEngineManager.stopEngine();
        document.close();
        Assertions.assertNull(Access.client);
        Assertions.assertFalse(IronPdfEngineManager.isEngineActive());
    }

    @Test
    @Timeout(120)
    public final void RestartManyTimes() {
        for (int i = 0; i < 5; i++) {
            IronPdfEngineManager.restartEngine();
            Assertions.assertTrue(IronPdfEngineManager.isEngineActive());
        }
    }

    /** An application can use an engine that another program started on the same port. Before, this took 60 seconds. */
    @Test
    @Timeout(60)
    public final void UsesTheEngineOfAnotherProgramOnThePort() throws Exception {
        IronPdfEngineManager.startEngine();
        IronPdfEngineManager.stopEngine();
        String engine = Access.getAvailableIronPdfEngineFile().get().getAbsolutePath();
        Process other = new ProcessBuilder(Access.buildEngineCommand(engine, "127.0.0.1",
                Setting_Api.connectionMode.getPort())).redirectErrorStream(true).start();
        try {
            BufferedReader output = new BufferedReader(new InputStreamReader(other.getInputStream()));
            String line;
            do {
                line = output.readLine();
                Assertions.assertNotNull(line, "the other engine stopped");
            } while (!line.trim().equals("IronPdfEngine is up"));
            Thread drain = new Thread(() -> output.lines().forEach(ignored -> { }));
            drain.setDaemon(true);
            drain.start();

            long start = System.nanoTime();
            IronPdfEngineManager.startEngine();
            Assertions.assertTrue(IronPdfEngineManager.isEngineActive());
            Assertions.assertTrue(System.nanoTime() - start < 30_000_000_000L);
        } finally {
            IronPdfEngineManager.stopEngine();
            Access.stopProcess(other, 5000, Access.ENGINE_KILL_TIMEOUT_MS);
        }
    }

    /** Before, this took about 140 seconds and did not name the cause. */
    @Test
    @Timeout(60)
    public final void PortInUseGivesAClearError() throws IOException {
        IronPdfEngineManager.startEngine();
        IronPdfEngineManager.stopEngine();
        try (ServerSocket other = new ServerSocket(Setting_Api.connectionMode.getPort(), 50,
                InetAddress.getByName("127.0.0.1"))) {
            Thread closesConnections = new Thread(() -> {
                try {
                    while (true) {
                        other.accept().close();
                    }
                } catch (IOException ignored) {
                    // the test closed the socket
                }
            });
            closesConnections.setDaemon(true);
            closesConnections.start();

            RuntimeException e = Assertions.assertThrows(RuntimeException.class, IronPdfEngineManager::startEngine);
            Assertions.assertTrue(e.getMessage().contains("stopped during start-up"), e.getMessage());
            Assertions.assertTrue(e.getMessage().contains("address already in use"), e.getMessage());
        }
        // The next start works, and does not wait for the connection of the failed start.
        long start = System.nanoTime();
        IronPdfEngineManager.startEngine();
        Assertions.assertTrue(IronPdfEngineManager.isEngineActive());
        Assertions.assertTrue(System.nanoTime() - start < 20_000_000_000L);
    }
}
