package com.wordtrail.adapter;

import com.wordtrail.usecase.BackupInspection;

/** A message for the view and, for a validated preview, the exact input for confirmation. */
public final class BackupViewModel {
    public final String message;
    final BackupInspection inspection;

    BackupViewModel(String message, BackupInspection inspection) {
        this.message = message;
        this.inspection = inspection;
    }
}
