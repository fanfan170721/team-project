package com.wordtrail.usecase;

import com.wordtrail.entity.Role;
import com.wordtrail.entity.User;
import com.wordtrail.usecase.port.BackupRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LearningResourcesTest {
    private final SessionContext session = new SessionContext();
    private final Repository repository = new Repository();
    private final BackupInteractor input = new BackupInteractor(repository, session);
    private final Result result = new Result();

    @Test void exportAndInspectionRequireASessionAndFile() {
        assertThrows(AppException.class, () -> input.exportTo("backup.json", result));
        assertThrows(AppException.class, () -> input.inspect("backup.json", result));
        signIn("allen");
        assertThrows(AppException.class, () -> input.exportTo(null, result));
        assertThrows(AppException.class, () -> input.inspect(" ", result));
        input.exportTo("backup.json", result);
        assertEquals("allen", repository.exportedBy);
        assertEquals("backup.json", result.destination);
        input.inspect("backup.json", result);
        assertEquals("allen", result.preview.targetAccount);
        assertEquals("source-owner", result.preview.archiveOwner);
        assertEquals("allen", session.requireUser().getUsername());
    }

    @Test void restoreRequiresAConfirmedPreviewForTheSignedInAccount() {
        signIn("allen");
        assertThrows(AppException.class, () -> input.restore(null, true, result));
        input.inspect("first.json", result);
        assertThrows(AppException.class, () -> input.restore(result.preview, false, result));
        session.signOut();
        assertThrows(AppException.class, () -> input.restore(result.preview, true, result));
        signIn("peer");
        assertThrows(AppException.class, () -> input.restore(result.preview, true, result));
        assertEquals("peer", session.requireUser().getUsername());
        assertNull(repository.restoredBy);
        assertNull(result.recovery);
    }

    @Test void failedRestoreKeepsSessionAndSuccessfulRestoreSignsOutBeforeReportingRecovery() {
        signIn("allen");
        input.inspect("selected.json", result);
        repository.failRestore = true;
        assertThrows(AppException.class, () -> input.restore(result.preview, true, result));
        assertEquals("allen", session.requireUser().getUsername());
        assertNull(result.recovery);
        repository.failRestore = false;
        long before = session.getVersion();
        input.restore(result.preview, true, result);
        assertEquals("allen", repository.restoredBy);
        assertEquals("selected.json", repository.source);
        assertEquals("validated-digest", repository.digest);
        assertEquals("recovery.json", result.recovery);
        assertEquals(before + 1, session.getVersion());
    }

    private void signIn(String name) {
        session.signIn(new User(name, "hash", Role.LEARNER));
    }

    private final class Result implements BackupOutputBoundary {
        private String destination;
        private BackupInspection preview;
        private String recovery;

        @Override public void exported(String path) {
            destination = path;
        }
        @Override public void inspected(BackupInspection value) {
            preview = value;
        }
        @Override public void restored(String path) {
            assertThrows(AppException.class, session::requireUser);
            recovery = path;
        }
    }

    private static final class Repository implements BackupRepository {
        private String exportedBy;
        private String restoredBy;
        private String source;
        private String digest;
        private boolean failRestore;

        @Override public void exportLearning(String user, String path) {
            exportedBy = user;
        }
        @Override public BackupInspection inspectLearning(String user, String path) {
            return new BackupInspection(path, "validated-digest", "source-owner", user);
        }
        @Override public String restoreLearning(String user, String path, String checked) {
            if (failRestore) {
                throw new AppException("Recovery write failed.");
            }
            restoredBy = user;
            source = path;
            digest = checked;
            return "recovery.json";
        }
    }
}
