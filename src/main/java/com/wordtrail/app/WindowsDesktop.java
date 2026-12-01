package com.wordtrail.app;

import java.net.URI;
import java.nio.file.Path;

/** Entry point for the native Windows launcher. The command-line JAR keeps its existing defaults. */
public final class WindowsDesktop {
    private WindowsDesktop() { }

    public static void main(String[] args) {
        Main.main(launchArguments(args, System.getProperty("wordtrail.profileUri"), System.getenv("LOCALAPPDATA"),
                System.getProperty("user.home")));
    }

    static String[] launchArguments(String[] args, String profileUri, String localData, String userHome) {
        if (args.length != 0) { return args; }
        Path profile;
        if (profileUri != null) {
            profile = Path.of(URI.create(profileUri));
        } else if (localData != null && !localData.isBlank()) {
            profile = Path.of(localData, "WordTrail", "profile");
        } else {
            profile = Path.of(userHome, ".wordtrail");
        }
        return new String[]{"--data-dir", profile.toString()};
    }
}
