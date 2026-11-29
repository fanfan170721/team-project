package com.wordtrail.usecase;

import com.wordtrail.usecase.port.BackupRepository;

public final class BackupInteractor implements BackupUseCase {
    private final BackupRepository repository;
    private final SessionContext session;

    public BackupInteractor(BackupRepository repository, SessionContext session) {
        this.repository = repository;
        this.session = session;
    }

    @Override
    public void exportTo(String destination, BackupOutputBoundary output) {
        String username = session.requireUser().getUsername();
        repository.exportLearning(username, requiredPath(destination));
        output.exported(destination);
    }

    @Override
    public void inspect(String source, BackupOutputBoundary output) {
        String username = session.requireUser().getUsername();
        output.inspected(repository.inspectLearning(username, requiredPath(source)));
    }

    @Override
    public void restore(BackupInspection inspection, boolean confirmed, BackupOutputBoundary output) {
        String username = session.requireUser().getUsername();
        if (inspection == null || !username.equals(inspection.targetAccount)) {
            throw new AppException("Validate the backup for the current account first.");
        }
        if (!confirmed) {
            throw new AppException("Confirm replacement of your learning records first.");
        }
        String recoveryFile = repository.restoreLearning(username, inspection.source, inspection.digest);
        session.signOut();
        output.restored(recoveryFile);
    }

    private static String requiredPath(String value) {
        if (value == null || value.isBlank()) {
            throw new AppException("Choose a backup file first.");
        }
        return value;
    }
}
