package soccer.internal;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static soccer.api.GameRules.MAX_BALL_SPEED;

/**
 * The sounds of the game window: the referee's whistle, kicks and the crowd after a goal.
 * The files are WAV files in {@code res/sounds}; replace them to change the sounds. A missing
 * file, or a computer without sound, just means silence.
 */
final class SoundEffects {

    /** Kicks slower than this (px/s), such as dribbling touches, make no sound. */
    static final double KICK_SOUND_MIN_SPEED = 200;
    /** At most one kick sound in this time. */
    private static final long KICK_SOUND_MIN_INTERVAL_MS = 120;
    /** Copies of the kick sound, so quick kicks can overlap. */
    private static final int KICK_VOICES = 3;

    private final Clip whistle;
    private final Clip halfTimeWhistle;
    private final Clip fullTimeWhistle;
    private final Clip goal;
    private final Clip[] kicks = new Clip[KICK_VOICES];
    private final List<Clip> all = new ArrayList<>();
    private final List<Clip> pausedClips = new ArrayList<>();

    private int nextKick;
    private long lastKickNanos;
    private boolean muted;

    SoundEffects(String directory) {
        List<String> missing = new ArrayList<>();
        whistle = load(directory, "whistle.wav", missing);
        halfTimeWhistle = load(directory, "whistle-half-time.wav", missing);
        fullTimeWhistle = load(directory, "whistle-full-time.wav", missing);
        goal = load(directory, "goal.wav", missing);
        for (int i = 0; i < KICK_VOICES; i++)
            kicks[i] = load(directory, "kick.wav", i == 0 ? missing : new ArrayList<>());
        if (!missing.isEmpty())
            System.out.println("No sound for " + String.join(", ", missing) + ".");
    }

    private Clip load(String directory, String name, List<String> missing) {
        try {
            byte[] data = Files.readAllBytes(new File(directory, name).toPath());
            AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data));
            Clip clip = AudioSystem.getClip();
            clip.open(in);
            all.add(clip);
            return clip;
        } catch (Exception | LinkageError e) {
            // No file, an unreadable file or no sound device: play nothing.
            missing.add(name);
            return null;
        }
    }

    /** The referee's whistle for a kick-off. */
    void whistle() {
        play(whistle, 1);
    }

    void halfTimeWhistle() {
        play(halfTimeWhistle, 1);
    }

    void fullTimeWhistle() {
        play(fullTimeWhistle, 1);
    }

    /** The crowd celebrating a goal. */
    void goal() {
        play(goal, 1);
    }

    /** A kick of the given ball speed (px/s): silent below {@link #KICK_SOUND_MIN_SPEED}, louder for harder kicks. */
    void kick(double speed) {
        if (speed < KICK_SOUND_MIN_SPEED)
            return;
        long now = System.nanoTime();
        if (now - lastKickNanos < KICK_SOUND_MIN_INTERVAL_MS * 1_000_000)
            return;
        lastKickNanos = now;
        double strength = (speed - KICK_SOUND_MIN_SPEED) / (MAX_BALL_SPEED - KICK_SOUND_MIN_SPEED);
        play(kicks[nextKick], 0.45 + 0.55 * Math.min(1, strength));
        nextKick = (nextKick + 1) % KICK_VOICES;
    }

    private void play(Clip clip, double volume) {
        if (clip == null || muted)
            return;
        clip.stop();
        clip.setFramePosition(0);
        setVolume(clip, volume);
        clip.start();
    }

    private static void setVolume(Clip clip, double volume) {
        if (!clip.isControlSupported(FloatControl.Type.MASTER_GAIN))
            return;
        FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
        float db = (float) (20 * Math.log10(Math.max(volume, 1e-4)));
        gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
    }

    /** Pausing the game pauses the sounds that are playing; resuming continues them. */
    void setPaused(boolean paused) {
        if (paused) {
            for (Clip clip : all) {
                if (clip.isRunning()) {
                    clip.stop();
                    pausedClips.add(clip);
                }
            }
        } else {
            if (!muted)
                for (Clip clip : pausedClips)
                    clip.start();
            pausedClips.clear();
        }
    }

    void setMuted(boolean muted) {
        this.muted = muted;
        if (muted) {
            for (Clip clip : all)
                clip.stop();
            pausedClips.clear();
        }
    }

    boolean isMuted() {
        return muted;
    }

    void close() {
        for (Clip clip : all)
            clip.close();
    }
}
