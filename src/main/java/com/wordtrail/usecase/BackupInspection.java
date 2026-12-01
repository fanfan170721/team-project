package com.wordtrail.usecase;

/** The archive bytes and destination account validated together before a restore. */
public final class BackupInspection {
    public final String source;
    public final String digest;
    public final String archiveOwner;
    public final String targetAccount;

    public BackupInspection(String source, String digest, String archiveOwner, String targetAccount) {
        this.source = source;
        this.digest = digest;
        this.archiveOwner = archiveOwner;
        this.targetAccount = targetAccount;
    }
}
