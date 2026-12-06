import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Creates a self-contained Windows app image from exactly one verified, shaded JAR. */
class PackageWindows {
    public static void main(String[] args) throws Exception {
        if (args.length < 2 || args.length > 3) {
            throw new IllegalArgumentException("Usage: java tools/PackageWindows.java JAR OUTPUT_DIR [PROFILE_DIR]");
        }
        Path packager = Path.of(System.getProperty("java.home"), "bin", "jpackage.exe");
        if (!Files.isRegularFile(packager)) {
            throw new IllegalStateException("Run this tool on Windows with a JDK that includes jpackage (17 or later).");
        }
        Path jar = Path.of(args[0]).toRealPath();
        Path destination = Files.createDirectories(Path.of(args[1]).toAbsolutePath().normalize());
        if (Files.exists(destination.resolve("WordTrail"))) {
            throw new IllegalArgumentException("Choose an output directory without an existing WordTrail app.");
        }
        Path input = Files.createTempDirectory("wordtrail-jpackage-");
        Path stagedJar = input.resolve("wordtrail.jar");
        try {
            Files.copy(jar, stagedJar);
            List<String> command = new ArrayList<>(List.of(packager.toString(), "--type", "app-image",
                    "--name", "WordTrail", "--dest", destination.toString(), "--input", input.toString(),
                    "--main-jar", "wordtrail.jar", "--main-class", "com.wordtrail.app.WindowsDesktop",
                    "--add-modules", "java.se,jdk.crypto.ec,jdk.charsets,jdk.unsupported",
                    "--icon", Path.of("tools", "WordTrail.ico").toRealPath().toString(),
                    "--vendor", "WordTrail", "--description", "Vocabulary learning"));
            if (args.length == 3) {
                Path profile = Path.of(args[2]).toAbsolutePath().normalize();
                command.add("--java-options");
                command.add("-Dwordtrail.profileUri=" + profile.toUri().toASCIIString());
            }
            int exit = new ProcessBuilder(command).inheritIO().start().waitFor();
            if (exit != 0) { throw new IllegalStateException("jpackage exited with status " + exit); }
        } finally {
            Files.deleteIfExists(stagedJar);
            Files.deleteIfExists(input);
        }
        Path app = destination.resolve("WordTrail");
        for (String required : List.of("WordTrail.exe", "app/wordtrail.jar", "runtime/bin/server/jvm.dll")) {
            if (!Files.isRegularFile(app.resolve(required))) { throw new IllegalStateException("Missing " + required); }
        }
        Path java = Path.of(System.getProperty("java.home"), "bin", "java.exe");
        int speech = new ProcessBuilder(java.toString(), "tools/InstallDesktopVoices.java",
                app.resolve("app").resolve("voices").toString()).inheritIO().start().waitFor();
        if (speech != 0) { throw new IllegalStateException("Could not package the offline English voices."); }
        System.out.println("Created " + app.resolve("WordTrail.exe"));
    }
}
