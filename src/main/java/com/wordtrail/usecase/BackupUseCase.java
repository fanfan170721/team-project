package com.wordtrail.usecase;

public interface BackupUseCase {
    void exportTo(String destination, BackupOutputBoundary output);
    void inspect(String source, BackupOutputBoundary output);
    void restore(BackupInspection inspection, boolean confirmed, BackupOutputBoundary output);
}
