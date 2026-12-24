package util;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.BooleanControl;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import model.enums.GamePhase;


public final class MusicPlayer {

    public static final String TRACK_BGM = "sounds/bgm.ogg";
    public static final String TRACK_NIGHT = "sounds/night.ogg";
    public static final String TRACK_DAY = "sounds/day.ogg";
    public static final String TRACK_DISCUSS = "sounds/discuss.ogg";
    public static final String TRACK_VOTE = "sounds/vote.ogg";
    public static final String TRACK_WOLF_WIN = "sounds/wolf-win.ogg";
    public static final String TRACK_VILLAGE_WIN = "sounds/village-win.ogg";

    private static final float DEFAULT_VOLUME = 0.65f;
    private static final Logger LOGGER = AppLogger.getLogger(MusicPlayer.class);
    private static MusicPlayer instance;

    private final ExecutorService audioExecutor;
    private final AtomicLong commandSequence = new AtomicLong();

    private Clip activeClip;
    private String currentTrack;
    private boolean currentLoop;
    private boolean muted;
    private float volume = DEFAULT_VOLUME;
    private boolean audioUnavailableLogged;

    public MusicPlayer() {
        this.audioExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "werewolf-bgm-player");
            thread.setDaemon(true);
            return thread;
        });
    }

    public static synchronized MusicPlayer getInstance() {
        if (instance == null) {
            instance = new MusicPlayer();
        }
        return instance;
    }

    public void playMenuBgm() {
        playLoop(TRACK_BGM);
    }

    public void playForPhase(GamePhase phase) {
        if (phase == null) {
            stop();
            return;
        }
        if (phase == GamePhase.LOBBY) {
            playMenuBgm();
            return;
        }
        switch (phase) {
            case NIGHT:
                playLoop(TRACK_NIGHT);
                break;
            case DAWN:
                playLoop(TRACK_DAY);
                break;
            case DAY_DISCUSSION:
                playLoop(TRACK_DISCUSS);
                break;
            case DAY_VOTING:
                playLoop(TRACK_VOTE);
                break;
            case FINISHED:
                break;
            default:
                stop();
                break;
        }
    }

    public void playForOutcome(String outcome) {
        if ("VILLAIN_WIN".equals(outcome)) {
            playOnce(TRACK_WOLF_WIN);
        } else if ("HERO_WIN".equals(outcome)) {
            playOnce(TRACK_VILLAGE_WIN);
        } else {
            playOnce(TRACK_DAY);
        }
    }

    public void playLoop(String resourcePath) {
        play(resourcePath, true);
    }

    public void playOnce(String resourcePath) {
        play(resourcePath, false);
    }

    private void play(String resourcePath, boolean loop) {
        if (resourcePath == null || resourcePath.trim().isEmpty()) {
            stop();
            return;
        }
        final String normalized = resourcePath.replace('\\', '/').trim();
        final long sequence = commandSequence.incrementAndGet();

        audioExecutor.submit(() -> {
            if (sequence != commandSequence.get()) {
                return;
            }
            if (normalized.equals(currentTrack) && currentLoop == loop && activeClip != null && activeClip.isOpen()) {
                applyGainAndMute(activeClip);
                if (!muted && !activeClip.isRunning()) {
                    startClip(activeClip, loop);
                }
                return;
            }

            closeActiveClip();
            currentTrack = normalized;
            currentLoop = loop;

            if (muted) {
                return;
            }

            Clip nextClip = loadClip(normalized);
            if (nextClip == null) {
                return;
            }
            if (sequence != commandSequence.get() || muted) {
                nextClip.close();
                return;
            }

            activeClip = nextClip;
            applyGainAndMute(activeClip);
            startClip(activeClip, loop);
        });
    }

    public void stop() {
        final long sequence = commandSequence.incrementAndGet();
        audioExecutor.submit(() -> {
            if (sequence != commandSequence.get()) {
                return;
            }
            currentTrack = null;
            currentLoop = false;
            closeActiveClip();
        });
    }

    public synchronized boolean isMuted() {
        return muted;
    }

    public synchronized float getVolume() {
        return volume;
    }

    public synchronized String getCurrentTrack() {
        return currentTrack;
    }

    public boolean toggleMute() {
        boolean nextMuted;
        synchronized (this) {
            nextMuted = !muted;
        }
        setMuted(nextMuted);
        return nextMuted;
    }

    public void setMuted(boolean mute) {
        synchronized (this) {
            this.muted = mute;
        }
        final long sequence = commandSequence.incrementAndGet();
        audioExecutor.submit(() -> {
            if (sequence != commandSequence.get()) {
                return;
            }
            if (mute) {
                closeActiveClip();
                return;
            }
            if (currentTrack != null && (activeClip == null || !activeClip.isOpen())) {
                Clip reopened = loadClip(currentTrack);
                if (reopened == null || sequence != commandSequence.get() || isMuted()) {
                    if (reopened != null) {
                        reopened.close();
                    }
                    return;
                }
                activeClip = reopened;
                applyGainAndMute(activeClip);
                startClip(activeClip, currentLoop);
            } else if (activeClip != null && activeClip.isOpen()) {
                applyGainAndMute(activeClip);
                if (!activeClip.isRunning()) {
                    startClip(activeClip, currentLoop);
                }
            }
        });
    }

    public void setVolume(float newVolume) {
        float clamped = Math.max(0.0f, Math.min(1.0f, newVolume));
        synchronized (this) {
            this.volume = clamped;
        }
        audioExecutor.submit(() -> {
            if (activeClip != null && activeClip.isOpen()) {
                applyGainAndMute(activeClip);
            }
        });
    }

    private void startClip(Clip clip, boolean loop) {
        clip.setFramePosition(0);
        if (loop) {
            clip.loop(Clip.LOOP_CONTINUOUSLY);
        } else {
            clip.start();
        }
    }

    private void applyGainAndMute(Clip clip) {
        boolean isCurrentlyMuted = isMuted();
        if (clip.isControlSupported(BooleanControl.Type.MUTE)) {
            BooleanControl muteControl = (BooleanControl) clip.getControl(BooleanControl.Type.MUTE);
            muteControl.setValue(isCurrentlyMuted);
        }
        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float level = isCurrentlyMuted ? 0.0f : getVolume();
            float decibels = level <= 0.0001f
                ? gain.getMinimum()
                : (float) (20.0 * Math.log10(level));
            decibels = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), decibels));
            gain.setValue(decibels);
        }
    }

    private void closeActiveClip() {
        if (activeClip != null) {
            try {
                activeClip.stop();
            } catch (Exception ignored) {
            }
            try {
                activeClip.close();
            } catch (Exception ignored) {
            }
            activeClip = null;
        }
    }

    private Clip loadClip(String relativePath) {
        try (InputStream raw = openResourceStream(relativePath)) {
            if (raw == null) {
                LOGGER.warning("File audio tidak ditemukan: " + relativePath);
                return null;
            }
            try (BufferedInputStream buffered = new BufferedInputStream(raw);
                 AudioInputStream encoded = AudioSystem.getAudioInputStream(buffered)) {
                AudioFormat base = encoded.getFormat();
                if (AudioFormat.Encoding.PCM_SIGNED.equals(base.getEncoding())) {
                    Clip clip = AudioSystem.getClip();
                    clip.open(encoded);
                    return clip;
                }
                AudioFormat pcm = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    base.getSampleRate(),
                    16,
                    base.getChannels(),
                    base.getChannels() * 2,
                    base.getSampleRate(),
                    false
                );
                byte[] data;
                try (AudioInputStream decoded = AudioSystem.getAudioInputStream(pcm, encoded);
                     ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = decoded.read(buffer)) >= 0) {
                        if (read > 0) {
                            out.write(buffer, 0, read);
                        }
                    }
                    data = out.toByteArray();
                }
                int aligned = data.length - (data.length % pcm.getFrameSize());
                Clip clip = AudioSystem.getClip();
                clip.open(pcm, data, 0, aligned);
                return clip;
            }
        } catch (LineUnavailableException | IllegalArgumentException e) {
            if (!audioUnavailableLogged) {
                audioUnavailableLogged = true;
                LOGGER.warning("Perangkat audio tidak tersedia: " + e.getMessage());
            }
            return null;
        } catch (UnsupportedAudioFileException | IOException e) {
            LOGGER.warning("Gagal memuat audio " + relativePath + ": " + e.getMessage());
            return null;
        }
    }

    private InputStream openResourceStream(String relativePath) throws IOException {
        URL classpathUrl = MusicPlayer.class.getResource("/" + relativePath);
        if (classpathUrl != null) {
            return classpathUrl.openStream();
        }
        File file = findProjectResource(relativePath);
        if (file != null) {
            return new FileInputStream(file);
        }
        return null;
    }

    private static File findProjectResource(String relativePath) {
        File workingDir = new File(System.getProperty("user.dir"));
        File found = findResourceFrom(workingDir, relativePath);
        if (found != null) {
            return found;
        }
        URL codeLocation = MusicPlayer.class.getProtectionDomain().getCodeSource() == null
            ? null
            : MusicPlayer.class.getProtectionDomain().getCodeSource().getLocation();
        if (codeLocation == null || !"file".equalsIgnoreCase(codeLocation.getProtocol())) {
            return null;
        }
        try {
            File location = new File(codeLocation.toURI());
            File classDir = location.isFile() ? location.getParentFile() : location;
            return findResourceFrom(classDir, relativePath);
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static File findResourceFrom(File directory, String relativePath) {
        for (int level = 0; directory != null && level < 6; level++, directory = directory.getParentFile()) {
            File candidate = new File(new File(directory, "resources"), relativePath);
            if (candidate.isFile()) {
                return candidate;
            }
        }
        return null;
    }
}
