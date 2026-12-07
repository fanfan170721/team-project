import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Build-time only. The installed app synthesizes offline and makes no requests to these hosts. */
class InstallDesktopVoices {
    private static final String RELEASE = "https://github.com/rhasspy/piper/releases/download/2023.11.14-2/";
    private static final String MODEL = "https://huggingface.co/rhasspy/piper-voices/resolve/"
            + "a6a610ca99eea18a5730d7db5b46ad129b80d5ac/en/";
    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(25)).build();
    private final Path cache;
    private final Path output;

    private InstallDesktopVoices(Path output) throws IOException {
        this.output = Files.createDirectories(output.toAbsolutePath().normalize());
        this.cache = Files.createDirectories(Path.of(System.getProperty("java.io.tmpdir"), "wordtrail-voice-cache-v1"));
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) { throw new IllegalArgumentException("Usage: java tools/InstallDesktopVoices.java OUTPUT"); }
        new InstallDesktopVoices(Path.of(args[0])).install();
    }

    private void install() throws Exception {
        Path runtime = verified(RELEASE + "piper_windows_amd64.zip", "f3c58906402b24f3a96d92145f58acba6d86c9b5db896d207f78dc80811efcea");
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(runtime))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                if (!entry.getName().startsWith("piper/") || entry.isDirectory()) { continue; }
                String name = entry.getName().substring("piper/".length());
                if (!(name.equals("piper.exe") || name.endsWith(".dll") || name.startsWith("espeak-ng-data/"))) { continue; }
                Path dest = output.resolve(name).normalize();
                if (!dest.startsWith(output)) { throw new IOException("Invalid engine archive path."); }
                Files.createDirectories(dest.getParent());
                Files.copy(zip, dest, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        model("en-US", "en_US/ljspeech/medium/en_US-ljspeech-medium", "6f52a751e2349abe7a76735eb09dc1875298c77ea2342ffd2fef79ff81b87f22",
                "141d612cc0a95ed7efc1ca936b845c2364967f2e9217c5dbfcf69fc4d6c65860");
        model("en-GB", "en_GB/southern_english_female/low/en_GB-southern_english_female-low", "f2f37aed1b3a093476f719d1379ba0c0b1b1cf6f1ef99288e2ebf502971a07c3",
                "a1af43310f8756161506e849a2863d342a98b0853af9e2437581d39e9922d0e5");
        Path sources = Files.createDirectories(output.resolve("sources"));
        source(sources, "espeak-ng", "https://codeload.github.com/rhasspy/espeak-ng/zip/0f65aa301e0d6bae5e172cc74197d32a6182200f",
                "150fc955926a084a77ebe25c9e8287bde2e2a17bbf9b23a25c147b556837949f");
        source(sources, "piper-phonemize", "https://codeload.github.com/rhasspy/piper-phonemize/zip/fccd4f335aa68ac0b72600822f34d84363daa2bf",
                "d4d899cca03114a6b2e68635dcdb7fba48b70599e36a481dfe6b6d9e2b37aa84");
        source(sources, "piper", "https://codeload.github.com/rhasspy/piper/zip/refs/tags/2023.11.14-2",
                "48b4eef63a3694c1349c3227c94d6dc54c1d07849e058f40f33e8391f8487539");
        Path notices = Files.createDirectories(output.resolve("notices"));
        try (var files = Files.list(Path.of("src/main/resources/licenses/speech"))) {
            for (Path file : (Iterable<Path>) files::iterator) {
                Files.copy(file, notices.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        System.out.println("Included the English (US and UK) neural voices and licence notices.");
    }

    private void source(Path directory, String name, String url, String hash) throws Exception {
        Files.copy(verified(url, hash), directory.resolve(name + ".zip"), StandardCopyOption.REPLACE_EXISTING);
    }

    private void model(String accent, String prefix, String modelHash, String configHash) throws Exception {
        String url = MODEL + prefix + ".onnx";
        Files.copy(verified(url, modelHash), output.resolve(accent + ".onnx"), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(verified(url + ".json", configHash), output.resolve(accent + ".onnx.json"), StandardCopyOption.REPLACE_EXISTING);
    }

    private Path verified(String url, String hash) throws Exception {
        Path file = cache.resolve(hash);
        if (Files.isRegularFile(file) && digest(file).equals(hash)) { return file; }
        Path download = Files.createTempFile(cache, "download-", ".part");
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(4))
                    .header("User-Agent", "WordTrail-desktop-build").build();
            var response = HTTP.send(request, HttpResponse.BodyHandlers.ofFile(download));
            if (response.statusCode() != 200 || !digest(download).equals(hash)) {
                throw new IOException("Voice download failed its HTTP or SHA-256 check: " + url);
            }
            Files.move(download, file, StandardCopyOption.REPLACE_EXISTING);
            return file;
        } finally { Files.deleteIfExists(download); }
    }

    private static String digest(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(file)) {
            byte[] block = new byte[65536];
            for (int n; (n = input.read(block)) != -1;) { digest.update(block, 0, n); }
        }
        return java.util.HexFormat.of().formatHex(digest.digest());
    }
}
