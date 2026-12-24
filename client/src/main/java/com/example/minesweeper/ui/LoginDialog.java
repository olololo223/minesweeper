package com.example.minesweeper.ui;

import com.example.minesweeper.net.GameClient;
import com.example.minesweeper.net.WebApiClient;
import com.example.minesweeper.protocol.payload.LoginResponse;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

/**
 * Вход и регистрация.
 *
 * Учётные данные проверяет web-сервер (Spring Boot, :8080): он возвращает JWT.
 * С этим токеном клиент подключается к игровому серверу Netty (:9000).
 * Пароль на игровой сервер больше не передаётся.
 */
public class LoginDialog extends JDialog {

    // ---- Вход ----
    private final JTextField loginUsername = new JTextField("player", 16);
    private final JPasswordField loginPassword = new JPasswordField(16);
    private final JButton loginButton = new JButton("Войти");

    // ---- Регистрация ----
    private final JTextField registerUsername = new JTextField(16);
    private final JPasswordField registerPassword = new JPasswordField(16);
    private final JPasswordField registerConfirm = new JPasswordField(16);
    private final JButton registerButton = new JButton("Создать аккаунт");

    // ---- Настройки подключения ----
    private final JTextField webUrlField;
    private final JTextField hostField;
    private final JTextField portField;
    private final JCheckBox tlsCheck = new JCheckBox("TLS");
    private final JTextField certField = new JTextField("server-cert.pem", 14);

    private final JButton offlineButton = new JButton("Играть без сети");
    private final JLabel statusLabel = new JLabel(" ");

    private GameClient client;
    /** Пользователь явно выбрал «Играть без сети». */
    private boolean offlineChosen;

    public LoginDialog(Frame owner) {
        super(owner, "Вход в игру", true);

        // Закрытие окна входа — это выход из приложения, а не офлайн-игра.
        // Офлайн-режим включается только кнопкой «Играть без сети».
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                System.exit(0);
            }
        });

        Properties p = loadClientProps();
        webUrlField = new JTextField(
                p.getProperty("web.url", "http://localhost:8080"), 22);
        hostField = new JTextField(p.getProperty("server.host", "localhost"), 14);
        portField = new JTextField(p.getProperty("server.port", "9000"), 6);

        setLayout(new BorderLayout(8, 8));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Вход", buildLoginTab());
        tabs.addTab("Регистрация", buildRegisterTab());
        add(tabs, BorderLayout.CENTER);

        add(buildSettingsPanel(), BorderLayout.SOUTH);

        statusLabel.setForeground(Color.RED);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        add(statusLabel, BorderLayout.NORTH);

        loginButton.addActionListener(e -> doLogin());
        registerButton.addActionListener(e -> doRegister());
        offlineButton.addActionListener(e -> {
            offlineChosen = true;
            client = null;
            dispose();
        });

        getRootPane().setDefaultButton(loginButton);

        pack();
        setLocationRelativeTo(owner);
    }

    private JPanel buildLoginTab() {
        JPanel form = formPanel();
        int row = 0;
        row = addRow(form, row, "Имя игрока:", loginUsername);
        row = addRow(form, row, "Пароль:", loginPassword);
        row = addRow(form, row, "", loginButton);
        return wrap(form);
    }

    private JPanel buildRegisterTab() {
        JPanel form = formPanel();
        int row = 0;
        row = addRow(form, row, "Имя игрока:", registerUsername);
        row = addRow(form, row, "Пароль:", registerPassword);
        row = addRow(form, row, "Повтор пароля:", registerConfirm);
        addRow(form, row, "", registerButton);
        return wrap(form);
    }

    private JPanel wrap(JPanel form) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panel.add(form, BorderLayout.NORTH);
        return panel;
    }

    private static JPanel formPanel() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        return form;
    }

    private static int addRow(JPanel form, int row, String label, JComponent field) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = row;
        form.add(new JLabel(label), c);
        c.gridx = 1;
        form.add(field, c);
        return row + 1;
    }

    private JPanel buildSettingsPanel() {
        JPanel outer = new JPanel(new BorderLayout(8, 4));
        outer.setBorder(BorderFactory.createTitledBorder("Подключение"));

        JPanel grid = new JPanel(new GridBagLayout());
        int row = 0;
        row = addRow(grid, row, "Web API:", webUrlField);
        row = addRow(grid, row, "Игровой сервер:", hostField);
        row = addRow(grid, row, "Порт:", portField);

        JPanel tls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        tls.add(tlsCheck);
        tls.add(new JLabel("Сертификат:"));
        tls.add(certField);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = row;
        c.gridwidth = 2;
        grid.add(tls, c);

        outer.add(grid, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(offlineButton);
        outer.add(buttons, BorderLayout.SOUTH);

        return outer;
    }

    public GameClient getClient() {
        return client;
    }

    /** true, если игрок нажал «Играть без сети». */
    public boolean isOfflineChosen() {
        return offlineChosen;
    }

    // ============ ВХОД ============

    private void doLogin() {
        String username = loginUsername.getText().trim();
        String password = new String(loginPassword.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            showErrorText("Введите имя и пароль");
            return;
        }

        runAuth("Входим...", () -> {
            WebApiClient api = createWebApi();
            WebApiClient.AuthResult auth = api.login(username, password);
            return connectWithToken(api, auth);
        });
    }

    // ============ РЕГИСТРАЦИЯ ============

    private void doRegister() {
        String username = registerUsername.getText().trim();
        String password = new String(registerPassword.getPassword());
        String confirm = new String(registerConfirm.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            showErrorText("Введите имя и пароль");
            return;
        }
        if (username.length() < 3) {
            showErrorText("Имя минимум 3 символа");
            return;
        }
        if (password.length() < 4) {
            showErrorText("Пароль минимум 4 символа");
            return;
        }
        if (!password.equals(confirm)) {
            showErrorText("Пароли не совпадают");
            return;
        }

        runAuth("Регистрируемся...", () -> {
            WebApiClient api = createWebApi();
            WebApiClient.AuthResult auth = api.register(username, password);
            return connectWithToken(api, auth);
        });
    }

    /** Общая часть: web-аутентификация → подключение к Netty с JWT. */
    private GameClient connectWithToken(WebApiClient api,
                                        WebApiClient.AuthResult auth) throws Exception {
        GameClient c = new GameClient(
                hostField.getText().trim(),
                Integer.parseInt(portField.getText().trim()),
                tlsCheck.isSelected(),
                certField.getText().trim());
        c.setWebApi(api);

        c.connect().get(10, TimeUnit.SECONDS);
        LoginResponse resp = c.loginWithToken(auth.token())
                .get(5, TimeUnit.SECONDS);
        if (!resp.success) {
            c.close();
            throw new RuntimeException(resp.message);
        }
        return c;
    }

    private WebApiClient createWebApi() {
        return new WebApiClient(webUrlField.getText().trim());
    }

    // ============ ВСПОМОГАТЕЛЬНОЕ ============

    private interface AuthCall {
        GameClient call() throws Exception;
    }

    private void runAuth(String status, AuthCall call) {
        if (!validatePort()) return;

        setButtons(false);
        statusLabel.setForeground(Color.DARK_GRAY);
        statusLabel.setText(status);

        new SwingWorker<GameClient, Void>() {
            @Override
            protected GameClient doInBackground() throws Exception {
                return call.call();
            }

            @Override
            protected void done() {
                try {
                    client = get();
                    dispose();
                } catch (Exception ex) {
                    showError(unwrap(ex));
                    setButtons(true);
                }
            }
        }.execute();
    }

    private boolean validatePort() {
        try {
            Integer.parseInt(portField.getText().trim());
            return true;
        } catch (NumberFormatException ex) {
            showErrorText("Некорректный порт игрового сервера");
            return false;
        }
    }

    private void setButtons(boolean enabled) {
        loginButton.setEnabled(enabled);
        registerButton.setEnabled(enabled);
        offlineButton.setEnabled(enabled);
    }

    private void showErrorText(String message) {
        statusLabel.setForeground(Color.RED);
        statusLabel.setText(message);
    }

    private void showError(Throwable cause) {
        statusLabel.setForeground(Color.RED);
        String message = cause.getMessage();
        if (cause instanceof WebApiClient.ApiException
                && ((WebApiClient.ApiException) cause).getStatus() == 401) {
            message = message == null ? "Неверное имя или пароль" : message;
        }
        if (cause.getCause() instanceof java.net.ConnectException
                || cause instanceof java.net.ConnectException) {
            message = "Не удалось подключиться к серверу. Проверьте адреса и запущен ли web-сервер.";
        }
        statusLabel.setText("Ошибка: " + (message == null ? cause.toString() : message));
    }

    private static Throwable unwrap(Exception ex) {
        Throwable cause = ex.getCause();
        while (cause != null && cause.getCause() != null) cause = cause.getCause();
        return cause != null ? cause : ex;
    }

    private static Properties loadClientProps() {
        Properties p = new Properties();
        try (InputStream in = LoginDialog.class.getClassLoader()
                .getResourceAsStream("client.properties")) {
            if (in != null) p.load(in);
        } catch (IOException ignored) {}
        return p;
    }
}
