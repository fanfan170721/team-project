package com.wordtrail.data;

import com.sun.speech.freetts.Voice;
import com.sun.speech.freetts.audio.NullAudioPlayer;
import com.sun.speech.freetts.en.us.cmu_us_kal.KevinVoiceDirectory;
import com.wordtrail.entity.PronunciationClip;
import com.wordtrail.usecase.port.PronunciationClient;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/** Generates speech locally for any word, including terms added after installation. */
public final class OfflinePronunciationClient implements PronunciationClient {
    private final Path voices;
    private final Map<String, PronunciationClip> cache = new LinkedHashMap<>(64, 0.75f, true);

    public OfflinePronunciationClient() { this(defaultVoices()); }

    public OfflinePronunciationClient(Path voices) { this.voices = voices; }

    private static Path defaultVoices() {
        try {
            return Path.of(OfflinePronunciationClient.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                    .resolveSibling("voices");
        } catch (java.net.URISyntaxException failure) {
            throw new IllegalStateException("Invalid application location.", failure);
        }
    }

    @Override public synchronized PronunciationClip fetch(String word, String preferredAccent)
            throws IOException, InterruptedException {
        String text = word.strip().replaceAll("\\s+", " ");
        if (text.isEmpty()) { throw new IOException("Enter an English word."); }
        String accent = "en-GB".equals(preferredAccent) ? "en-GB" : "en-US";
        String key = accent + "|" + text;
        PronunciationClip clip = cache.get(key);
        if (clip != null) { return clip; }
        if (Files.isRegularFile(voices.resolve("piper.exe")) && Files.isRegularFile(voices.resolve(accent + ".onnx"))) {
            try { clip = neural(text, accent); }
            catch (IOException unavailable) { /* The portable voice also works if the installation is incomplete. */ }
        }
        if (clip == null) { clip = portable(text); }
        if (cache.size() >= 48) { cache.remove(cache.keySet().iterator().next()); }
        cache.put(key, clip);
        return clip;
    }

    private PronunciationClip neural(String text, String accent) throws IOException, InterruptedException {
        Path wave = Files.createTempFile("wordtrail-voice-", ".wav");
        Process process = null;
        try {
            process = new ProcessBuilder(voices.resolve("piper.exe").toString(), "--model",
                    voices.resolve(accent + ".onnx").toString(), "--espeak_data", voices.resolve("espeak-ng-data").toString(),
                    "--output_file", wave.toString(), "--quiet").redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            try (java.io.OutputStream input = process.getOutputStream()) {
                input.write((text + "\n").getBytes(StandardCharsets.UTF_8));
            }
            if (!process.waitFor(20, TimeUnit.SECONDS) || process.exitValue() != 0
                    || Files.size(wave) < 80 || Files.size(wave) > 5_000_000) {
                throw new IOException("The neural voice did not produce audio.");
            }
            String model = accent.equals("en-GB") ? "Southern English" : "LJ Speech";
            return new PronunciationClip(Files.readAllBytes(wave), accent, "Piper · " + model, "Offline neural voice");
        } finally {
            if (process != null && process.isAlive()) { process.destroyForcibly().waitFor(); }
            Files.deleteIfExists(wave);
        }
    }

    private static PronunciationClip portable(String text) throws IOException, InterruptedException {
        if (Thread.currentThread().isInterrupted()) { throw new InterruptedException(); }
        Voice voice = java.util.Arrays.stream(new KevinVoiceDirectory().getVoices())
                .filter(item -> "kevin16".equals(item.getName())).findFirst().orElseThrow();
        WaveBuffer buffer = new WaveBuffer();
        voice.setAudioPlayer(buffer);
        try {
            voice.allocate();
            if (!voice.speak(text) || buffer.samples.size() == 0) { throw new IOException("The portable voice produced no audio."); }
            return new PronunciationClip(buffer.wave(), "en-US", "FreeTTS · CMU Kevin", "Offline portable voice");
        } finally {
            voice.deallocate();
        }
    }

    /** Capture the synthesizer's PCM without opening an output device. Playback stays behind the player port. */
    private static final class WaveBuffer extends NullAudioPlayer {
        private final ByteArrayOutputStream samples = new ByteArrayOutputStream();
        @Override public boolean write(byte[] bytes) { return write(bytes, 0, bytes.length); }
        @Override public boolean write(byte[] bytes, int offset, int length) {
            samples.write(bytes, offset, length);
            return true;
        }
        byte[] wave() throws IOException {
            AudioFormat format = getAudioFormat();
            try (AudioInputStream pcm = new AudioInputStream(new ByteArrayInputStream(samples.toByteArray()),
                    format, samples.size() / format.getFrameSize())) {
                ByteArrayOutputStream result = new ByteArrayOutputStream();
                AudioSystem.write(pcm, AudioFileFormat.Type.WAVE, result);
                return result.toByteArray();
            }
        }
    }
}
