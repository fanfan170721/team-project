package com.wordtrail.usecase;

public interface BackupOutputBoundary {
    void exported(String destination);
    void inspected(BackupInspection inspection);
    void restored(String recoveryFile);
}
