package com.wordtrail.app;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class WindowsDesktopTest {
    @TempDir Path directory;

    @Test void nativeLaunchKeepsProfilesSeparateFromItsInstallationAndWorkingDirectory() {
        Path local = directory.resolve("Local");
        String[] empty = {};
        assertArrayEquals(new String[]{"--data-dir", local.resolve("WordTrail/profile").toString()},
                WindowsDesktop.launchArguments(empty, null, local.toString(), directory.toString()));
        assertArrayEquals(new String[]{"--data-dir", directory.resolve(".wordtrail").toString()},
                WindowsDesktop.launchArguments(empty, null, "", directory.toString()));
        Path existing = directory.resolve("previous profile #1");
        assertArrayEquals(new String[]{"--data-dir", existing.toString()},
                WindowsDesktop.launchArguments(empty, existing.toUri().toASCIIString(), local.toString(), directory.toString()));
    }

    @Test void explicitArgumentsOverridePackagedDefaultsIncludingDiagnostics() {
        String[] args = {"--data-dir", directory.toString()};
        assertSame(args, WindowsDesktop.launchArguments(args, null, null, null));
        String[] help = {"--help"};
        assertSame(help, WindowsDesktop.launchArguments(help, null, null, null));
    }
}
