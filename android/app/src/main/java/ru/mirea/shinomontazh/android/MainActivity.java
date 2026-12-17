package ru.mirea.shinomontazh.android;

import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.View;
import android.widget.*;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;

import ru.mirea.shinomontazh.android.net.ApiClient;
import ru.mirea.shinomontazh.android.model.AuthModels.UserView;

public class MainActivity extends AppCompatActivity {

    final int BG = Color.parseColor("#101114");
    final int PANEL = Color.parseColor("#1D2025");
    final int ACCENT = Color.parseColor("#FF8B35");
    final int WHITE = Color.parseColor("#F5F5F5");
    final int MUTED = Color.parseColor("#A1A5AD");

    private LinearLayout content;
    private ApiClient api;

    private final ExecutorService worker =
            Executors.newSingleThreadExecutor();

    interface Result<T> {
        void accept(T value);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowCompat.getInsetsController(
                getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_main);

        content = findViewById(R.id.content);
        api = ApiClient.get(this);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.root), (view, insets) -> {

                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars() |
                            WindowInsetsCompat.Type.ime());

                    view.setPadding(
                            bars.left, bars.top, bars.right, bars.bottom);

                    return insets;
                });

        reset();
        title("ШИНОМОНТАЖ", 30);
        TextView status = text("Восстановление сессии...", 15, MUTED);

        run(api::restore, user -> {
            if (user == null) showLogin();
            else openUser(user);
        }, error -> showLogin());
    }

    int dp(int value) {
        return Math.round(value *
                getResources().getDisplayMetrics().density);
    }

    void reset() {
        content.removeAllViews();
        content.setBackgroundColor(BG);
    }

    GradientDrawable background(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    void add(View view, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                -1, -2);
        lp.bottomMargin = dp(margin);
        content.addView(view, lp);
    }

    TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        add(t, 12);
        return t;
    }

    void title(String value, int size) {
        TextView t = text(value, size, WHITE);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    }

    EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextColor(WHITE);
        e.setHintTextColor(MUTED);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setTextSize(16);
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        e.setBackground(background(PANEL, 8));
        add(e, 14);
        return e;
    }

    Button button(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setMinHeight(dp(52));
        b.setTextColor(primary ? BG : WHITE);
        b.setBackgroundTintList(null);
        b.setBackground(background(primary ? ACCENT : PANEL, 8));
        add(b, 10);
        return b;
    }

    <T> void run(
            Callable<T> task,
            Result<T> success,
            Result<String> failure) {

        worker.execute(() -> {
            try {
                T value = task.call();
                runOnUiThread(() -> {
                    if (!isDestroyed()) success.accept(value);
                });
            } catch (Exception e) {
                String message = e instanceof java.net.ConnectException
                        ? "Нет подключения к серверу"
                        : e instanceof java.net.SocketTimeoutException
                        ? "Сервер не отвечает"
                        : e.getMessage();

                runOnUiThread(() -> {
                    if (!isDestroyed()) failure.accept(
                            message == null ? "Ошибка подключения" : message);
                });
            }
        });
    }

    private void showLogin() {
        reset();

        text("SERVICE MANAGEMENT  /  01", 12, ACCENT);
        title("ШИНОМОНТАЖ", 32);
        text("Информационная система автосервиса", 15, MUTED);

        title("Вход в систему", 24);

        EditText email = field("Электронная почта",
                InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);

        EditText password = field("Пароль",
                InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD);

        Button login = button("Войти в систему", true);
        TextView status = text("", 14, ACCENT);

        login.setOnClickListener(v -> {
            String mail = email.getText().toString().trim();
            String pass = password.getText().toString();

            if (mail.isEmpty() || pass.isEmpty()) {
                status.setText("Заполните логин и пароль");
                return;
            }

            login.setEnabled(false);
            status.setText("Подключение к серверу...");

            run(() -> api.login(mail, pass), user -> {
                password.setText("");
                openUser(user);
            }, error -> {
                login.setEnabled(true);
                status.setText(error);
            });
        });

        text("RTU MIREA  /  КР №4", 12, MUTED);
    }

    private void openUser(UserView user) {
        if (user.mustChangePassword) {
            showPassword(user, true);
        } else {
            showHome(user);
        }
    }

    void showHome(UserView user) {
        reset();

        text("SERVICE MANAGEMENT  /  02", 12, ACCENT);
        title("Главная", 32);

        String name = user.displayName == null ||
                user.displayName.isEmpty()
                ? user.email : user.displayName;

        title(name, 22);
        text(user.email, 14, MUTED);
        text("Роль: " + user.role, 14, ACCENT);

        title("Управление", 20);

        BusinessScreens screens = new BusinessScreens(this, api, user);

        button("Аналитическая панель", false)
                .setOnClickListener(v -> screens.analytics());

        button("Заказы", false)
                .setOnClickListener(v -> screens.orders("", null, false, 0));

        button("Клиенты", false)
                .setOnClickListener(v -> screens.clients());

        if ("ADMIN".equals(user.role)) {
            button("Пользователи", false)
                .setOnClickListener(v -> screens.users());

            button("Журнал аудита", false)
                .setOnClickListener(v -> screens.audit(0, "", ""));
        }

        button("Импорт и экспорт CSV", false)
                .setOnClickListener(v -> screens.csv());

        button("Сменить пароль", false)
                .setOnClickListener(v -> showPassword(user, false));

        Button logout = button("Выйти из аккаунта", true);

        logout.setOnClickListener(v -> {
            logout.setEnabled(false);
            run(() -> {
                api.logout();
                return true;
            }, ok -> showLogin(), error -> showLogin());
        });

        text("Подключено к Spring Boot", 12, MUTED);
    }

    private void pending(String label) {
        Button b = button(label, false);
        b.setOnClickListener(v ->
                Toast.makeText(this,
                        "Подключим на следующем этапе",
                        Toast.LENGTH_SHORT).show());
    }

    private void showPassword(UserView user, boolean required) {
        reset();

        title("Смена пароля", 28);

        if (required) {
            text("Необходимо изменить временный пароль",
                    15, ACCENT);
        }

        int type = InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD;

        EditText oldPassword = field("Текущий пароль", type);
        EditText newPassword = field("Новый пароль", type);
        EditText repeat = field("Повторите пароль", type);

        Button save = button("Сохранить пароль", true);
        TextView status = text("", 14, ACCENT);

        save.setOnClickListener(v -> {
            String old = oldPassword.getText().toString();
            String next = newPassword.getText().toString();

            if (old.isEmpty() || next.length() < 12 ||
                    next.length() > 72) {
                status.setText("Введите текущий пароль и новый от 12 до 72 символов");
                return;
            }

            if (!next.equals(repeat.getText().toString())) {
                status.setText("Пароли не совпадают");
                return;
            }

            save.setEnabled(false);

            run(() -> {
                api.changePassword(old, next);
                return true;
            }, ok -> {
                showLogin();
                Toast.makeText(this,
                        "Пароль изменён. Войдите снова",
                        Toast.LENGTH_LONG).show();
            }, error -> {
                save.setEnabled(true);
                status.setText(error);
            });
        });

        if (!required) {
            button("Назад", false)
                    .setOnClickListener(v -> showHome(user));
        }

        button("Выйти", false).setOnClickListener(v ->
                run(() -> {
                    api.logout();
                    return true;
                }, ok -> showLogin(), error -> showLogin()));
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private Result<android.net.Uri> csvCallback;

    private final androidx.activity.result.ActivityResultLauncher<
        android.content.Intent> csvLauncher =
        registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts
                .StartActivityForResult(),
            result -> {
                Result<android.net.Uri> callback = csvCallback;
                csvCallback = null;

                if (callback != null &&
                    result.getResultCode() == RESULT_OK &&
                    result.getData() != null &&
                    result.getData().getData() != null) {
                    callback.accept(result.getData().getData());
                }
            });

    void chooseCsv(boolean save, Result<android.net.Uri> callback) {
        android.content.Intent intent = new android.content.Intent(
            save ? android.content.Intent.ACTION_CREATE_DOCUMENT :
                   android.content.Intent.ACTION_OPEN_DOCUMENT);

        intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        intent.setType(save ? "text/csv" : "*/*");

        if (save) {
            intent.putExtra(android.content.Intent.EXTRA_TITLE,
                "shinomontazh-orders.csv");
        }

        csvCallback = callback;
        csvLauncher.launch(intent);
    }
}
