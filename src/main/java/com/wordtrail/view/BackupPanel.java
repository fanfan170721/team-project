package com.wordtrail.view;

import com.wordtrail.adapter.BackupController;
import com.wordtrail.adapter.BackupViewModel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.File;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.filechooser.FileNameExtensionFilter;

final class BackupPanel extends JPanel implements Refreshable {
    interface Picker { String choose(boolean export); }

    private static final String INSTRUCTIONS =
            "Back up your words, saved meanings, results and guided-study checkpoints.\n"
            + "Backups contain learning data only. Keep these files private.\n"
            + "Restore replaces this account's learning data and creates a recovery copy first.";
    private final JTextArea details = Ui.display(INSTRUCTIONS);
    private final JCheckBox confirm = new JCheckBox("Replace my learning records with this validated backup");
    private final JButton restore = Ui.primaryButton("backup.restore", "Restore and sign out");
    private BackupViewModel preview;

    BackupPanel(BackupController controller, UiTasks tasks, Runnable afterRestore) {
        this(controller, tasks, afterRestore, BackupPanel::chooseFile);
    }

    private static String chooseFile(boolean export) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("WordTrail JSON backup", "json"));
        if (export) {
            chooser.setSelectedFile(new File("wordtrail-learning-backup.json"));
        }
        int result = export ? chooser.showSaveDialog(null) : chooser.showOpenDialog(null);
        return result == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile().getAbsolutePath() : null;
    }

    BackupPanel(BackupController controller, UiTasks tasks, Runnable afterRestore, Picker picker) {
        super(new BorderLayout());
        JPanel page = Ui.page("Backup & restore", "Carry your learning to another computer.");
        details.setName("backup.details");
        page.add(Ui.scroll(details), BorderLayout.CENTER);
        JButton export = Ui.button("backup.export", "Export learning backup");
        JButton inspect = Ui.button("backup.inspect", "Choose and validate backup");
        confirm.setName("backup.confirm");
        confirm.setOpaque(false);
        clearPreview();
        JPanel actions = new JPanel(new GridLayout(0, 1, 0, 8));
        actions.setOpaque(false);
        actions.add(Ui.row(export, inspect));
        actions.add(confirm);
        actions.add(restore);
        page.add(actions, BorderLayout.SOUTH);
        add(page);

        export.addActionListener(event -> {
            clearPreview();
            String destination = picker.choose(true);
            if (destination == null) {
                tasks.message("Backup export cancelled.");
                return;
            }
            tasks.run("Exporting learning backup", () -> controller.exportTo(destination),
                    result -> details.setText(result.message));
        });
        inspect.addActionListener(event -> {
            clearPreview();
            String source = picker.choose(false);
            if (source == null) {
                tasks.message("Backup selection cancelled.");
                return;
            }
            tasks.run("Validating learning backup", () -> controller.inspect(source), result -> {
                preview = result;
                details.setText(result.message);
                confirm.setEnabled(true);
            });
        });
        confirm.addActionListener(event -> restore.setEnabled(preview != null && confirm.isSelected()));
        restore.addActionListener(event -> {
            BackupViewModel selected = preview;
            boolean accepted = confirm.isSelected();
            clearPreview();
            tasks.run("Restoring learning backup", () -> controller.restore(selected, accepted), result -> {
                afterRestore.run();
                tasks.message(result.message);
            });
        });
    }

    private void clearPreview() {
        preview = null;
        details.setText(INSTRUCTIONS);
        confirm.setSelected(false);
        confirm.setEnabled(false);
        restore.setEnabled(false);
    }

    @Override
    public void refresh() { }
}
