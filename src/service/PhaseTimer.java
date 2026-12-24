package service;

public class PhaseTimer {
    private Thread timerThread;
    private volatile boolean running;
    private volatile int remainingSeconds;
    private int generation;

    public PhaseTimer() {
        this.running = false;
        this.remainingSeconds = 0;
        this.generation = 0;
    }

    public synchronized void start(int durationSeconds, Runnable onTimeout) {
        stop();
        if (durationSeconds <= 0) {
            return;
        }
        this.remainingSeconds = durationSeconds;
        this.running = true;
        int myGen = ++generation;

        timerThread = new Thread(() -> runTimer(myGen, onTimeout), "werewolf-phase-timer");
        timerThread.setDaemon(true);
        timerThread.start();
    }

    private void runTimer(int myGen, Runnable onTimeout) {
        while (isStillCounting(myGen)) {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                return;
            }
            if (!tick(myGen)) {
                return;
            }
        }

        if (finishIfActive(myGen) && onTimeout != null) {
            onTimeout.run();
        }
    }

    private synchronized boolean isStillCounting(int myGen) {
        return running && generation == myGen && remainingSeconds > 0;
    }

    private synchronized boolean tick(int myGen) {
        if (!running || generation != myGen) {
            return false;
        }
        remainingSeconds--;
        return true;
    }

    private synchronized boolean finishIfActive(int myGen) {
        if (!running || generation != myGen) {
            return false;
        }
        running = false;
        return true;
    }

    public synchronized void triggerSoon(long delayMillis, Runnable onTimeout) {
        stop();
        this.remainingSeconds = 0;
        this.running = true;
        int myGen = ++generation;

        timerThread = new Thread(() -> {
            if (delayMillis > 0) {
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException e) {
                    return;
                }
            }
            if (finishIfActive(myGen) && onTimeout != null) {
                onTimeout.run();
            }
        }, "werewolf-phase-early-advance");
        timerThread.setDaemon(true);
        timerThread.start();
    }

    public synchronized void stop() {
        generation++;
        running = false;
        if (timerThread != null && timerThread != Thread.currentThread()) {
            timerThread.interrupt();
        }
        timerThread = null;
    }

    public int getRemainingSeconds() { return remainingSeconds; }

    public boolean isRunning() { return running; }
}
