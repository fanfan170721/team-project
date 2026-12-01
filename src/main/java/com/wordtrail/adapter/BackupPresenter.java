package com.wordtrail.adapter;

import com.wordtrail.usecase.BackupInspection;
import com.wordtrail.usecase.BackupOutputBoundary;

final class BackupPresenter implements BackupOutputBoundary {
    private BackupViewModel result;

    @Override
    public void exported(String destination) {
        String message = "Backup saved to:\n" + destination + "\nExisting files are never overwritten.";
        result = new BackupViewModel(message, null);
    }

    @Override
    public void inspected(BackupInspection inspection) {
        String message = "Backup for: " + inspection.archiveOwner
                + "\nThis replaces learning data for: " + inspection.targetAccount
                + "\nAccounts, passwords, roles and other learners remain unchanged."
                + "\nFile: " + inspection.source
                + "\nA recovery copy will be saved before replacement. You will be signed out.";
        result = new BackupViewModel(message, inspection);
    }

    @Override
    public void restored(String recoveryFile) {
        result = new BackupViewModel("Learning restored. Sign in to continue. Recovery copy: " + recoveryFile, null);
    }

    BackupViewModel result() {
        return java.util.Objects.requireNonNull(result, "The backup request produced no response.");
    }
}
