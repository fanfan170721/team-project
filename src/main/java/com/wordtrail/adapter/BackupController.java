package com.wordtrail.adapter;

import com.wordtrail.usecase.BackupOutputBoundary;
import com.wordtrail.usecase.BackupUseCase;
import java.util.function.Consumer;

public final class BackupController {
    private final BackupUseCase input;

    public BackupController(BackupUseCase input) {
        this.input = input;
    }

    public BackupViewModel exportTo(String destination) {
        return present(output -> input.exportTo(destination, output));
    }

    public BackupViewModel inspect(String source) {
        return present(output -> input.inspect(source, output));
    }

    public BackupViewModel restore(BackupViewModel preview, boolean confirmed) {
        return present(output -> input.restore(preview == null ? null : preview.inspection, confirmed, output));
    }

    private BackupViewModel present(Consumer<BackupOutputBoundary> request) {
        return ControllerCalls.call(() -> {
            BackupPresenter presenter = new BackupPresenter();
            request.accept(presenter);
            return presenter.result();
        });
    }
}
