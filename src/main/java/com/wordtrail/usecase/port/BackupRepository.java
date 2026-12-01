package com.wordtrail.usecase.port;

import com.wordtrail.usecase.BackupInspection;

/** Portable learning data for one account. */
public interface BackupRepository {
    void exportLearning(String username, String destination);
    BackupInspection inspectLearning(String username, String source);
    String restoreLearning(String username, String source, String expectedDigest);
}
