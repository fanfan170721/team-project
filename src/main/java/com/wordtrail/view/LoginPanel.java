package com.wordtrail.view;

import com.wordtrail.adapter.AppController;
import com.wordtrail.adapter.ViewModels;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Arrays;
import java.util.function.Consumer;
import javax.swing.*;

final class LoginPanel extends JPanel {
    private boolean registering;

    LoginPanel(AppController controller, UiTasks tasks, Consumer<ViewModels.Account> onLogin) {
        super(new GridBagLayout());
        boolean setup = controller.needsSetup();
        setBackground(Ui.BACKGROUND);
        JPanel card = Ui.surface(new BorderLayout(0, 18), 28);
        JLabel heading = Ui.heading("WordTrail", 30);
        heading.setIcon(Ui.icon("learning", 48, 48));
        heading.setIconTextGap(12);
        JLabel prompt = Ui.label("", 16);
        JPanel intro = new JPanel(new BorderLayout(0, 12));
        intro.setOpaque(false);
        intro.add(heading, BorderLayout.NORTH);
        intro.add(prompt, BorderLayout.SOUTH);
        card.add(intro, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        JTextField username = Ui.field("auth.username", 22);
        JPasswordField password = new JPasswordField(22);
        password.setName("auth.password");
        JPasswordField confirm = new JPasswordField(22);
        confirm.setName("auth.confirm");
        for (JPasswordField field : new JPasswordField[]{password, confirm}) {
            field.setFont(username.getFont());
            field.setBorder(username.getBorder());
        }
        Ui.formRow(form, 0, "Username", username);
        Ui.formRow(form, 1, "Password", password);
        JLabel confirmLabel = Ui.label("Confirm password", 14);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 2;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(7, 5, 7, 12);
        form.add(confirmLabel, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(confirm, c);
        card.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(0, 10));
        footer.setOpaque(false);
        JLabel rules = Ui.muted("Username: 3–30 letters, digits or underscores. Password: 8–128 characters.", 12);
        footer.add(rules, BorderLayout.NORTH);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton submit = Ui.primaryButton("auth.submit", "Log in");
        JButton mode = Ui.button("auth.mode", "Register a learner account");
        actions.add(submit);
        if (!setup) { actions.add(mode); }
        footer.add(actions, BorderLayout.SOUTH);
        card.add(footer, BorderLayout.SOUTH);

        Runnable updateMode = () -> {
            boolean creating = setup || registering;
            prompt.setText(setup ? "Create the first account on this device." : registering
                    ? "Create your learner account." : "Log in to your study profile.");
            confirm.setVisible(creating);
            confirmLabel.setVisible(creating);
            rules.setVisible(creating);
            submit.setText(setup ? "Create administrator" : registering ? "Create learner account" : "Log in");
            mode.setText(registering ? "Back to log in" : "Register a learner account");
            revalidate();
            repaint();
        };
        mode.addActionListener(event -> {
            registering = !registering;
            confirm.setText("");
            updateMode.run();
        });
        updateMode.run();
        submit.addActionListener(event -> {
            String name = username.getText();
            char[] secret = password.getPassword();
            char[] repeated = confirm.getPassword();
            password.setText("");
            confirm.setText("");
            if ((setup || registering) && !Arrays.equals(secret, repeated)) {
                Arrays.fill(secret, '\0');
                Arrays.fill(repeated, '\0');
                tasks.message("The passwords do not match.");
                return;
            }
            Arrays.fill(repeated, '\0');
            boolean createLearner = registering;
            tasks.run("Signing in", () -> setup ? controller.setup(name, secret)
                    : createLearner ? controller.register(name, secret) : controller.login(name, secret), onLogin);
        });
        password.addActionListener(event -> submit.doClick());
        confirm.addActionListener(event -> submit.doClick());
        add(card);
    }
}
