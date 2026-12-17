package ru.mirea.shinomontazh.android;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.Callable;

import ru.mirea.shinomontazh.android.model.AuthModels.UserView;
import ru.mirea.shinomontazh.android.model.BusinessModels.*;
import ru.mirea.shinomontazh.android.net.ApiClient;

public final class BusinessScreens {

    private final MainActivity a;
    private final ApiClient api;
    private final UserView user;

    private int generation = 0;

    private final String[] statuses = {
        "NEW", "IN_PROGRESS", "DONE", "CANCELLED"
    };

    private final String[] statusNames = {
        "Новый", "В работе", "Выполнен", "Отменён"
    };

    BusinessScreens(MainActivity a, ApiClient api, UserView user) {
        this.a = a;
        this.api = api;
        this.user = user;
    }

    private boolean canEdit() {
        return "ADMIN".equals(user.role) || "USER".equals(user.role);
    }

    private boolean admin() {
        return "ADMIN".equals(user.role);
    }

    private String statusName(String status) {
        for (int i = 0; i < statuses.length; i++) {
            if (statuses[i].equals(status)) return statusNames[i];
        }
        return status == null ? "—" : status;
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private String money(BigDecimal value) {
        return value == null ? "—" :
            String.format(Locale.forLanguageTag("ru-RU"),
                "%,.2f ₽", value);
    }

    private void begin(String name, Runnable back) {
        generation++;
        a.reset();
        a.button("‹ Назад", false).setOnClickListener(v -> {
            generation++;
            back.run();
        });
        a.text("SHINOMONTAZH / MANAGEMENT", 12, a.ACCENT);
        a.title(name, 28);
    }

    private void home() {
        generation++;
        a.showHome(user);
    }

    private void error(String message) {
        new AlertDialog.Builder(a)
            .setTitle("Ошибка")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show();
    }

    private <T> void load(
            Callable<T> task,
            MainActivity.Result<T> success,
            MainActivity.Result<String> failure) {

        int current = generation;

        a.run(task, result -> {
            if (current == generation) success.accept(result);
        }, message -> {
            if (current == generation) failure.accept(message);
        });
    }

    private EditText field(String label, String value, int type) {
        a.text(label, 13, a.MUTED);
        EditText e = a.field(label, type);
        e.setText(safe(value));
        return e;
    }

    private String value(EditText e) {
        return e.getText().toString().trim();
    }

    private CheckBox checkbox(String label, boolean checked) {
        CheckBox c = new CheckBox(a);
        c.setText(label);
        c.setTextColor(a.WHITE);
        c.setButtonTintList(ColorStateList.valueOf(a.ACCENT));
        c.setChecked(checked);
        a.add(c, 12);
        return c;
    }

    private Spinner spinner(String[] values, int selected) {
        Spinner spinner = new Spinner(a);

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                a, android.R.layout.simple_spinner_item, values) {

            @Override
            public View getView(int position, View view, ViewGroup parent) {
                TextView t = (TextView) super.getView(position, view, parent);
                t.setTextColor(a.WHITE);
                t.setPadding(a.dp(12), a.dp(14), a.dp(12), a.dp(14));
                return t;
            }

            @Override
            public View getDropDownView(
                    int position, View view, ViewGroup parent) {
                TextView t = (TextView) super.getDropDownView(
                        position, view, parent);
                t.setTextColor(Color.BLACK);
                t.setBackgroundColor(Color.WHITE);
                return t;
            }
        };

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        spinner.setAdapter(adapter);
        spinner.setBackground(a.background(a.PANEL, 8));
        spinner.setSelection(Math.max(0, selected));
        a.add(spinner, 12);

        return spinner;
    }

    private void confirm(String message, Runnable action) {
        new AlertDialog.Builder(a)
            .setTitle("Подтверждение")
            .setMessage(message)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Подтвердить", (d, w) -> action.run())
            .show();
    }

    private void toast(String message) {
        Toast.makeText(a, message, Toast.LENGTH_SHORT).show();
    }

    private void list(List<String> rows, MainActivity.Result<Integer> click) {

        RecyclerView recycler = new RecyclerView(a);
        recycler.setLayoutManager(new LinearLayoutManager(a));
        recycler.setNestedScrollingEnabled(false);

        recycler.setAdapter(new RecyclerView.Adapter<RowHolder>() {

            @Override
            public RowHolder onCreateViewHolder(ViewGroup parent, int type) {
                TextView t = new TextView(a);
                t.setTextColor(a.WHITE);
                t.setTextSize(15);
                t.setLineSpacing(a.dp(4), 1f);
                t.setPadding(a.dp(16), a.dp(16), a.dp(16), a.dp(16));
                t.setBackground(a.background(a.PANEL, 10));

                RecyclerView.LayoutParams lp =
                    new RecyclerView.LayoutParams(-1, -2);

                lp.bottomMargin = a.dp(10);
                t.setLayoutParams(lp);
                return new RowHolder(t);
            }

            @Override
            public void onBindViewHolder(RowHolder holder, int position) {
                holder.text.setText(rows.get(position));

                holder.text.setOnClickListener(v -> {
                    int index = holder.getBindingAdapterPosition();
                    if (index != RecyclerView.NO_POSITION) click.accept(index);
                });
            }

            @Override
            public int getItemCount() {
                return rows.size();
            }
        });

        a.add(recycler, 10);
    }

    private static class RowHolder extends RecyclerView.ViewHolder {
        final TextView text;

        RowHolder(TextView text) {
            super(text);
            this.text = text;
        }
    }

    public void orders(String query, String status, boolean archived, int page) {

        begin("Заказы", this::home);

        if (canEdit()) {
            a.button("+ Новый заказ", true)
                .setOnClickListener(v -> orderForm(null));
        }

        EditText search = field("Поиск заказа", query,
                InputType.TYPE_CLASS_TEXT);

        String[] filters = {
            "Все статусы", "Новый", "В работе", "Выполнен", "Отменён"
        };

        int selected = Arrays.asList(statuses).indexOf(status) + 1;

        Spinner filter = spinner(filters, selected);
        CheckBox archive = checkbox("Показать архив", archived);

        a.button("Найти / обновить", false).setOnClickListener(v -> {
            int i = filter.getSelectedItemPosition();
            orders(value(search), i == 0 ? null : statuses[i - 1],
                    archive.isChecked(), 0);
        });

        TextView info = a.text("Загрузка заказов...", 14, a.MUTED);

        load(() -> api.request(api.secured().searchOrders(
                query.isEmpty() ? null : query,
                status, archived, page, 10)), result -> {

            if (result == null || result.content == null) {
                info.setText("Сервер не вернул список");
                return;
            }

            info.setText("Найдено: " + result.totalElements +
                " | Страница " + (result.number + 1) +
                " из " + Math.max(1, result.totalPages));

            List<String> rows = new ArrayList<>();

            for (Order o : result.content) {
                rows.add(
                    safe(o.orderCode) + "   •   " + statusName(o.status) +
                    "\n" + safe(o.carBrand) + "  " + safe(o.carNumber) +
                    "\n" + safe(o.serviceType) + "  |  " + money(o.price) +
                    (o.priority ? "\nПриоритетный заказ" : "") +
                    (o.archived ? "\nВ архиве" : "")
                );
            }

            if (rows.isEmpty()) {
                a.text("Заказы не найдены", 16, a.MUTED);
            }

            list(rows, i -> details(result.content.get(i).id));

            if (canEdit() && !result.content.isEmpty()) {
                a.button("Массовые операции", false)
                    .setOnClickListener(v -> bulk(result.content, archived));
            }

            if (!result.first && result.number > 0) {
                a.button("‹ Предыдущая страница", false)
                    .setOnClickListener(v ->
                        orders(query, status, archived, page - 1));
            }

            if (!result.last && page + 1 < result.totalPages) {
                a.button("Следующая страница ›", false)
                    .setOnClickListener(v ->
                        orders(query, status, archived, page + 1));
            }

        }, info::setText);
    }

    private void details(int id) {

        begin("Карточка заказа",
                () -> orders("", null, false, 0));

        TextView info = a.text("Загрузка...", 14, a.MUTED);

        load(() -> api.request(api.secured().order(id)), o -> {

            if (o == null) {
                info.setText("Заказ не найден");
                return;
            }

            info.setText(safe(o.orderCode));
            a.title(safe(o.carBrand) + " " + safe(o.carNumber), 24);
            a.text(statusName(o.status), 16, a.ACCENT);
            a.text("Услуга: " + safe(o.serviceType), 16, a.WHITE);
            a.title(money(o.price), 26);
            a.text("ID клиента: " + o.clientId, 15, a.MUTED);
            a.text("Дата: " + safe(o.createDate), 14, a.MUTED);
            a.text("Версия записи: " + o.version, 13, a.MUTED);

            if (o.priority) {
                a.text("Приоритетный заказ", 14, a.ACCENT);
            }

            if (o.tags != null && !o.tags.isEmpty()) {
                a.text("Теги: " + String.join(", ", o.tags), 14, a.MUTED);
            }

            a.button("Заметки к заказу", false)
                .setOnClickListener(v -> notes(o));

            a.button("Оплата заказа", false)
                .setOnClickListener(v -> payment(o));

            if (canEdit() && !o.archived) {
                a.button("Редактировать", true)
                    .setOnClickListener(v -> orderForm(o));
            }

            if (canEdit()) {
                Button archive = a.button(
                    o.archived ? "Восстановить" : "Перенести в архив", false);

                archive.setOnClickListener(v -> confirm(
                    o.archived ? "Восстановить заказ?" :
                        "Перенести заказ в архив?", () -> {

                        archive.setEnabled(false);

                        load(() -> api.request(o.archived
                                ? api.secured().restoreOrder(o.publicId)
                                : api.secured().archiveOrder(o.publicId)),
                            result -> {
                                toast("Заказ обновлён");
                                orders("", null, o.archived ? false : true, 0);
                            },
                            message -> {
                                archive.setEnabled(true);
                                error(message);
                            });
                    }));
            }

        }, info::setText);
    }

    private void orderForm(Order old) {

        begin(old == null ? "Новый заказ" : "Редактирование",
                () -> {
                    if (old == null) orders("", null, false, 0);
                    else details(old.id);
                });

        TextView info = a.text("Загрузка клиентов...", 14, a.MUTED);

        load(() -> api.request(api.secured().clients()), result -> {

            if (result == null) {
                info.setText("Не удалось получить клиентов");
                return;
            }

            List<Client> clients = new ArrayList<>();

            for (Client c : result) {
                if (c.active || (old != null && c.id == old.clientId)) {
                    clients.add(c);
                }
            }

            if (clients.isEmpty()) {
                info.setText("Нет доступных клиентов");
                return;
            }

            info.setText("Заполните данные автомобиля");

            EditText brand = field("Марка автомобиля",
                    old == null ? "" : old.carBrand, InputType.TYPE_CLASS_TEXT);

            EditText number = field("Государственный номер",
                    old == null ? "" : old.carNumber, InputType.TYPE_CLASS_TEXT);

            EditText service = field("Тип услуги",
                    old == null ? "" : old.serviceType, InputType.TYPE_CLASS_TEXT);

            EditText price = field("Стоимость, ₽",
                    old == null || old.price == null ? "" :
                        old.price.toPlainString(),
                    InputType.TYPE_CLASS_NUMBER |
                    InputType.TYPE_NUMBER_FLAG_DECIMAL);

            String[] names = new String[clients.size()];
            int selected = 0;

            for (int i = 0; i < clients.size(); i++) {
                Client c = clients.get(i);
                names[i] = c.fullName + " (#" + c.id + ")";
                if (old != null && old.clientId == c.id) selected = i;
            }

            a.text("Клиент", 13, a.MUTED);
            Spinner client = spinner(names, selected);

            Spinner status = null;

            if (old != null) {
                a.text("Статус", 13, a.MUTED);
                status = spinner(statusNames,
                    Arrays.asList(statuses).indexOf(old.status));
            }

            final Spinner statusField = status;

            CheckBox priority = checkbox(
                "Приоритетный заказ", old != null && old.priority);

            Button save = a.button("Сохранить заказ", true);
            TextView message = a.text("", 14, a.ACCENT);

            save.setOnClickListener(v -> {

                String b = value(brand);
                String n = value(number);
                String t = value(service);

                if (b.isEmpty() || b.length() > 40 ||
                    n.isEmpty() || n.length() > 10 ||
                    t.isEmpty() || t.length() > 20) {
                    message.setText("Проверьте марку, номер и тип услуги");
                    return;
                }

                BigDecimal amount;

                try {
                    amount = new BigDecimal(
                        value(price).replace(',', '.'));

                    if (amount.signum() < 0 ||
                        amount.scale() > 2 ||
                        amount.compareTo(new BigDecimal("99999999.99")) > 0) {
                        throw new NumberFormatException();
                    }

                } catch (Exception e) {
                    message.setText("Введите корректную стоимость");
                    return;
                }

                JsonObject body = new JsonObject();
                body.addProperty("carBrand", b);
                body.addProperty("carNumber", n);
                body.addProperty("serviceType", t);
                body.addProperty("price", amount);
                body.addProperty("clientId",
                    clients.get(client.getSelectedItemPosition()).id);
                body.addProperty("priority", priority.isChecked());

                if (old != null) {
                    body.addProperty("status",
                        statuses[statusField.getSelectedItemPosition()]);
                    body.addProperty("version", old.version);
                }

                save.setEnabled(false);

                load(() -> api.request(old == null
                        ? api.secured().createOrder(body)
                        : api.secured().updateOrder(old.id, body)),
                    saved -> {
                        toast("Заказ сохранён");
                        if (saved != null) details(saved.id);
                        else orders("", null, false, 0);
                    },
                    err -> {
                        save.setEnabled(true);
                        message.setText(err);
                    });
            });

        }, info::setText);
    }

    public void clients() {

        begin("Клиенты", this::home);

        if (admin()) {
            a.button("+ Добавить клиента", true)
                .setOnClickListener(v -> clientForm(null));
        }

        a.button("Обновить список", false)
            .setOnClickListener(v -> clients());

        TextView info = a.text("Загрузка клиентов...", 14, a.MUTED);

        load(() -> api.request(api.secured().clients()), result -> {

            if (result == null) {
                info.setText("Нет данных");
                return;
            }

            info.setText("Всего клиентов: " + result.size());

            List<String> rows = new ArrayList<>();

            for (Client c : result) {
                rows.add(safe(c.fullName) +
                    "\n" + safe(c.phone) +
                    "\n" + safe(c.email) +
                    "\n" + (c.active ? "Активен" : "Неактивен"));
            }

            list(rows, i -> clientDetails(result.get(i)));

        }, info::setText);
    }

    private void clientDetails(Client c) {

        begin("Карточка клиента", this::clients);

        a.title(safe(c.fullName), 24);
        a.text("Телефон: " + safe(c.phone), 16, a.WHITE);
        a.text("Email: " + safe(c.email), 16, a.WHITE);
        a.text("Статус: " + (c.active ? "Активен" : "Неактивен"),
                14, a.ACCENT);

        if (admin()) {
            a.button("Редактировать клиента", true)
                .setOnClickListener(v -> clientForm(c));

            a.button(c.active ? "Деактивировать" : "Активировать", false)
                .setOnClickListener(v -> confirm(
                    "Изменить активность клиента?", () -> {
                        JsonObject body = new JsonObject();
                        body.addProperty("active", !c.active);

                        load(() -> api.request(
                            api.secured().clientActive(c.id, body)),
                            result -> {
                                toast("Статус изменён");
                                clients();
                            }, this::error);
                    }));
        }
    }

    private void clientForm(Client old) {

        begin(old == null ? "Новый клиент" : "Редактирование клиента",
                this::clients);

        EditText name = field("ФИО",
            old == null ? "" : old.fullName, InputType.TYPE_CLASS_TEXT);

        EditText phone = field("Телефон",
            old == null ? "" : old.phone, InputType.TYPE_CLASS_PHONE);

        EditText email = field("Email",
            old == null ? "" : old.email,
            InputType.TYPE_CLASS_TEXT |
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);

        Button save = a.button("Сохранить клиента", true);
        TextView message = a.text("", 14, a.ACCENT);

        save.setOnClickListener(v -> {

            if (value(name).isEmpty() || value(name).length() > 50 ||
                value(phone).isEmpty() || value(phone).length() > 15 ||
                value(email).length() > 50) {
                message.setText("Проверьте данные клиента");
                return;
            }

            JsonObject body = new JsonObject();
            body.addProperty("fullName", value(name));
            body.addProperty("phone", value(phone));
            body.addProperty("email",
                value(email).isEmpty() ? null : value(email));

            save.setEnabled(false);

            load(() -> api.request(old == null
                    ? api.secured().createClient(body)
                    : api.secured().updateClient(old.id, body)),
                result -> {
                    toast("Клиент сохранён");
                    clients();
                },
                err -> {
                    save.setEnabled(true);
                    message.setText(err);
                });
        });
    }

    private void metric(String label, String value) {
        a.text(label, 14, a.MUTED);
        a.title(value, 27);
    }

    private void bar(String label, long value, long max) {

        a.text(label + "  •  " + value, 14, a.WHITE);

        ProgressBar p = new ProgressBar(a, null,
            android.R.attr.progressBarStyleHorizontal);

        p.setMax(100);
        p.setProgress(max <= 0 ? 0 :
            (int) Math.min(100, Math.round(100.0 * value / max)));

        p.setProgressTintList(ColorStateList.valueOf(a.ACCENT));
        a.add(p, 14);
    }

    public void analytics() {

        begin("Аналитика", this::home);

        a.button("Прогноз нейросети", true)
            .setOnClickListener(v -> forecast(false));

        a.button("Демонстрационный прогноз", false)
            .setOnClickListener(v -> forecast(true));

        a.button("Обновить аналитику", false)
            .setOnClickListener(v -> analytics());

        TextView info = a.text("Загрузка статистики...", 14, a.MUTED);

        load(() -> api.request(api.secured().summary()), s -> {

            if (s == null) {
                info.setText("Нет данных");
                return;
            }

            info.setText("Статистика из PostgreSQL");

            metric("Всего заказов", String.valueOf(s.total));
            metric("Активные заказы", String.valueOf(s.active));
            metric("В архиве", String.valueOf(s.archived));
            metric("Приоритетные", String.valueOf(s.priority));
            metric("Средняя стоимость", money(s.averagePrice));
            metric("Сумма выполненных заказов", money(s.totalRevenue));

            a.title("Распределение по статусам", 20);

            if (s.byStatus != null) {
                long max = 1;

                for (long n : s.byStatus.values()) {
                    max = Math.max(max, n);
                }

                for (Map.Entry<String, Long> e : s.byStatus.entrySet()) {
                    bar(statusName(e.getKey()), e.getValue(), max);
                }
            }

        }, info::setText);
    }

    private String json(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() || !e.isJsonPrimitive()
            ? "—" : e.getAsString();
    }

    private void forecast(boolean demo) {

        begin("AI-прогноз", this::analytics);

        a.text("DGL + LSTM", 16, a.ACCENT);

        a.text(demo
            ? "Демонстрация на синтетических данных"
            : "Прогноз по истории реальных заказов", 15, a.MUTED);

        TextView info = a.text(
            "Обучение модели и расчёт прогноза...", 15, a.WHITE);

        load(() -> api.request(api.secured().forecast(demo)), data -> {

            if (data == null) {
                info.setText("Пустой ответ сервера");
                return;
            }

            if ("insufficient_data".equals(json(data, "status"))) {

                info.setText("Недостаточно исторических данных");

                a.text("Доступно дней: " +
                    json(data, "available_days"), 15, a.WHITE);

                a.text("Необходимо дней: " +
                    json(data, "required_days"), 15, a.WHITE);

                a.button("Запустить демонстрацию", true)
                    .setOnClickListener(v -> forecast(true));

                return;
            }

            if (!"ok".equals(json(data, "status"))) {
                info.setText("Статус: " + json(data, "status"));
                return;
            }

            info.setText("Источник: " +
                ("synthetic".equals(json(data, "source"))
                    ? "Синтетические данные" : json(data, "source")));

            metric("Прогноз заказов", json(data, "total_orders"));
            metric("Прогноз суммы заказов",
                json(data, "total_revenue") + " ₽");

            a.text("Дней обучения: " +
                json(data, "training_days"), 14, a.MUTED);

            a.text("Эпох: " + json(data, "epochs"), 14, a.MUTED);

            a.title("Прогноз по дням", 20);

            if (data.has("forecast") &&
                    data.get("forecast").isJsonArray()) {

                for (JsonElement element : data.getAsJsonArray("forecast")) {

                    if (!element.isJsonObject()) continue;

                    JsonObject day = element.getAsJsonObject();

                    a.text(json(day, "date") +
                        "  |  " + json(day, "orders") + " заказов" +
                        "\n" + json(day, "revenue") + " ₽",
                        15, a.WHITE);
                }
            }

            a.title("Качество модели", 20);

            String[][] metrics = {
                {"MAE заказов", "mae_orders"},
                {"MAE суммы", "mae_revenue"},
                {"RMSE заказов", "rmse_orders"},
                {"RMSE суммы", "rmse_revenue"},
                {"Precision", "precision_workload"},
                {"Recall", "recall_workload"},
                {"F1-score", "f1_workload"}
            };

            for (String[] m : metrics) {
                if (data.has(m[1])) {
                    a.text(m[0] + ": " + json(data, m[1]),
                        15, a.WHITE);
                }
            }

        }, info::setText);
    }

    // ==================== NOTES ====================

    private void notes(Order order) {
        begin("Заметки", () -> details(order.id));

        a.text(safe(order.orderCode), 14, a.ACCENT);

        if (canEdit() && !order.archived) {
            a.button("+ Добавить заметку", true)
                .setOnClickListener(v -> noteForm(order, null));
        }

        TextView info = a.text("Загрузка...", 14, a.MUTED);

        load(() -> api.request(
            api.secured().notes(order.publicId)), result -> {

            if (result == null || result.isEmpty()) {
                info.setText("Заметок пока нет");
                return;
            }

            info.setText("Всего: " + result.size());

            List<String> rows = new ArrayList<>();

            for (JsonObject n : result) {
                rows.add(
                    ("true".equals(json(n, "pinned")) ?
                        "ЗАКРЕПЛЕНО\n" : "") +
                    json(n, "body") + "\n" +
                    json(n, "authorEmail") + "\n" +
                    json(n, "createdAt"));
            }

            list(rows, i -> {
                JsonObject n = result.get(i);

                boolean owner = String.valueOf(user.id)
                    .equals(json(n, "authorUserId"));

                if (canEdit() && !order.archived &&
                    (admin() || owner)) {
                    noteForm(order, n);
                } else {
                    new AlertDialog.Builder(a)
                        .setTitle("Заметка")
                        .setMessage(json(n, "body"))
                        .setPositiveButton("OK", null)
                        .show();
                }
            });
        }, info::setText);
    }

    private void noteForm(Order order, JsonObject old) {
        begin(old == null ? "Новая заметка" : "Редактирование",
            () -> notes(order));

        EditText body = field("Текст заметки",
            old == null ? "" : json(old, "body"),
            InputType.TYPE_CLASS_TEXT |
            InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        body.setSingleLine(false);
        body.setMinLines(5);

        CheckBox pinned = checkbox("Закрепить заметку",
            old != null && "true".equals(json(old, "pinned")));

        Button save = a.button("Сохранить", true);

        save.setOnClickListener(v -> {
            String message = value(body);

            if (message.isEmpty() || message.length() > 2000) {
                error("Введите от 1 до 2000 символов");
                return;
            }

            JsonObject request = new JsonObject();
            request.addProperty("body", message);
            request.addProperty("pinned", pinned.isChecked());

            save.setEnabled(false);

            load(() -> api.request(old == null
                ? api.secured().addNote(order.publicId, request)
                : api.secured().updateNote(
                    order.publicId, old.get("id").getAsLong(), request)),
                result -> notes(order),
                err -> {
                    save.setEnabled(true);
                    error(err);
                });
        });

        if (old != null) {
            a.button("Удалить заметку", false)
                .setOnClickListener(v -> confirm(
                    "Удалить эту заметку?", () ->
                        load(() -> api.request(
                            api.secured().deleteNote(
                                order.publicId,
                                old.get("id").getAsLong())),
                            result -> notes(order), this::error)));
        }
    }

    // ==================== PAYMENT ====================

    private void payment(Order order) {
        begin("Оплата", () -> details(order.id));

        a.text("ЮKassa / тестовый режим", 14, a.ACCENT);
        a.title(money(order.price), 30);

        TextView status = a.text(
            "Получение статуса оплаты...", 16, a.WHITE);

        Button open = a.button("Перейти к оплате", true);
        open.setVisibility(View.GONE);

        a.button("Проверить статус", false)
            .setOnClickListener(v -> payment(order));

        if (canEdit() && !order.archived &&
            !"CANCELLED".equals(order.status)) {

            Button create = a.button("Создать тестовый платёж", false);

            create.setOnClickListener(v -> confirm(
                "Создать тестовый платёж на " +
                    money(order.price) + "?", () -> {

                    create.setEnabled(false);

                    load(() -> api.request(
                        api.secured().createPayment(order.publicId)),
                        result -> {
                            renderPayment(result, status, open);
                            create.setEnabled(true);
                        }, err -> {
                            create.setEnabled(true);
                            error(err);
                        });
                }));
        }

        load(() -> api.request(
            api.secured().paymentStatus(order.publicId)),
            result -> renderPayment(result, status, open),
            status::setText);
    }

    private void renderPayment(
            JsonObject result, TextView status, Button open) {

        open.setVisibility(View.GONE);

        if (result == null) {
            status.setText("Платёж не найден");
            return;
        }

        String state = json(result, "status");

        String label;

        switch (state) {
            case "succeeded": label = "Оплата прошла успешно"; break;
            case "pending": label = "Ожидает оплаты"; break;
            case "waiting_for_capture": label = "Ожидает подтверждения"; break;
            case "canceled": label = "Платёж отменён"; break;
            default: label = state;
        }

        status.setText("Статус: " + label);

        String url = json(result, "confirmationUrl");

        if (!"pending".equals(state)) return;

        android.net.Uri uri = android.net.Uri.parse(url);
        String host = uri.getHost();

        if (!"https".equals(uri.getScheme()) || host == null) return;

        if (!(host.equals("yoomoney.ru") ||
              host.endsWith(".yoomoney.ru") ||
              host.equals("yookassa.ru") ||
              host.endsWith(".yookassa.ru"))) return;

        open.setVisibility(View.VISIBLE);

        open.setOnClickListener(v -> {
            try {
                a.startActivity(new android.content.Intent(
                    android.content.Intent.ACTION_VIEW, uri));
            } catch (Exception e) {
                error("Не удалось открыть браузер");
            }
        });
    }

    // ==================== BULK ====================

    private void bulk(List<Order> orders, boolean archived) {
        begin("Массовые операции",
            () -> orders("", null, archived, 0));

        a.text("Выберите заказы с текущей страницы",
            14, a.MUTED);

        List<CheckBox> checks = new ArrayList<>();

        for (Order o : orders) {
            checks.add(checkbox(
                safe(o.orderCode) + " | " +
                safe(o.carBrand) + " | " + money(o.price), false));
        }

        String[] actions = {
            "ARCHIVE", "RESTORE", "SET_STATUS",
            "ADD_TAG", "REMOVE_TAG"
        };

        Spinner action = spinner(new String[]{
            "Архивировать", "Восстановить",
            "Изменить статус", "Добавить тег", "Удалить тег"
        }, archived ? 1 : 0);

        a.text("Новый статус (для изменения статуса)",
            13, a.MUTED);

        Spinner status = spinner(statusNames, 0);

        EditText tag = field("Тег (для операций с тегами)", "",
            InputType.TYPE_CLASS_TEXT);

        Button execute = a.button("Выполнить операцию", true);

        execute.setOnClickListener(v -> {

            com.google.gson.JsonArray ids =
                new com.google.gson.JsonArray();

            for (int i = 0; i < orders.size(); i++) {
                if (checks.get(i).isChecked() &&
                    orders.get(i).publicId != null) {
                    ids.add(orders.get(i).publicId);
                }
            }

            if (ids.size() == 0) {
                error("Выберите хотя бы один заказ");
                return;
            }

            String operation = actions[action.getSelectedItemPosition()];

            JsonObject body = new JsonObject();
            body.add("ids", ids);
            body.addProperty("action", operation);

            if ("SET_STATUS".equals(operation)) {
                body.addProperty("status",
                    statuses[status.getSelectedItemPosition()]);
            }

            if ("ADD_TAG".equals(operation) ||
                "REMOVE_TAG".equals(operation)) {

                if (value(tag).isEmpty()) {
                    error("Введите тег");
                    return;
                }

                body.addProperty("tag", value(tag));
            }

            confirm("Обработать заказов: " + ids.size() + "?", () -> {

                execute.setEnabled(false);

                load(() -> api.request(api.secured().bulk(body)),
                    result -> {
                        execute.setEnabled(true);

                        new AlertDialog.Builder(a)
                            .setTitle("Результат операции")
                            .setMessage(
                                "Успешно: " + json(result, "successful") +
                                "\nОшибок: " + json(result, "failed") +
                                "\n" + (result.has("errors")
                                    ? result.get("errors").toString() : ""))
                            .setPositiveButton("OK", (d, w) ->
                                orders("", null, archived, 0))
                            .show();
                    }, err -> {
                        execute.setEnabled(true);
                        error(err);
                    });
            });
        });
    }

    // ==================== ADMIN ====================

    public void users() {
        if (!admin()) {
            home();
            return;
        }

        begin("Пользователи", this::home);

        a.button("+ Создать пользователя", true)
            .setOnClickListener(v -> userForm(null));

        TextView info = a.text("Загрузка...", 14, a.MUTED);

        load(() -> api.request(api.secured().users()), result -> {

            if (result == null) {
                info.setText("Нет данных");
                return;
            }

            info.setText("Пользователей: " + result.size());

            List<String> rows = new ArrayList<>();

            for (UserView u : result) {
                rows.add(
                    safe(u.displayName) + "\n" +
                    safe(u.email) + "\n" +
                    u.role + " | " +
                    (u.enabled ? "Активен" : "Заблокирован"));
            }

            list(rows, i -> userDetails(result.get(i)));

        }, info::setText);
    }

    private void userDetails(UserView u) {
        begin("Профиль пользователя", this::users);

        a.title(safe(u.email), 22);
        a.text(safe(u.displayName), 16, a.WHITE);
        a.text("Роль: " + u.role, 16, a.ACCENT);

        a.text("Статус: " +
            (u.enabled ? "Активен" : "Заблокирован"),
            14, a.MUTED);

        a.button("Редактировать профиль", false)
            .setOnClickListener(v -> userForm(u));

        if (u.id == user.id) {
            a.text("Это ваш текущий аккаунт", 14, a.MUTED);
            return;
        }

        String[] roles = {"VIEWER", "USER", "ADMIN"};

        Spinner role = spinner(roles,
            Arrays.asList(roles).indexOf(u.role));

        a.button("Изменить роль", false)
            .setOnClickListener(v -> confirm(
                "Изменить права пользователя?", () -> {

                    JsonObject body = new JsonObject();
                    body.addProperty("role",
                        roles[role.getSelectedItemPosition()]);

                    load(() -> api.request(
                        api.secured().userRole(u.id, body)),
                        result -> users(), this::error);
                }));

        a.button(u.enabled ? "Заблокировать" : "Разблокировать", false)
            .setOnClickListener(v -> confirm(
                "Изменить доступ пользователя?", () -> {

                    JsonObject body = new JsonObject();
                    body.addProperty("enabled", !u.enabled);

                    load(() -> api.request(
                        api.secured().userEnabled(u.id, body)),
                        result -> users(), this::error);
                }));

        a.button("Сбросить пароль", true)
            .setOnClickListener(v -> confirm(
                "Сгенерировать новый временный пароль?", () ->
                    load(() -> api.request(
                        api.secured().resetPassword(u.id)),
                        this::credentials, this::error)));
    }

    private void userForm(UserView old) {
        begin(old == null ? "Новый пользователь" :
            "Редактирование профиля", this::users);

        EditText email = field("Email",
            old == null ? "" : old.email,
            InputType.TYPE_CLASS_TEXT |
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);

        EditText name = field("Имя",
            old == null ? "" : old.displayName,
            InputType.TYPE_CLASS_TEXT);

        String[] roles = {"VIEWER", "USER", "ADMIN"};

        Spinner role = old == null ? spinner(roles, 0) : null;

        Button save = a.button("Сохранить", true);

        save.setOnClickListener(v -> {

            if (!android.util.Patterns.EMAIL_ADDRESS
                    .matcher(value(email)).matches() ||
                    value(name).length() > 120) {
                error("Проверьте email и имя");
                return;
            }

            JsonObject body = new JsonObject();
            body.addProperty("email", value(email));
            body.addProperty("displayName", value(name));

            save.setEnabled(false);

            if (old == null) {
                body.addProperty("role",
                    roles[role.getSelectedItemPosition()]);

                load(() -> api.request(
                    api.secured().createUser(body)),
                    this::credentials,
                    err -> {
                        save.setEnabled(true);
                        error(err);
                    });
            } else {
                load(() -> api.request(
                    api.secured().updateUser(old.id, body)),
                    result -> users(),
                    err -> {
                        save.setEnabled(true);
                        error(err);
                    });
            }
        });
    }

    private void credentials(JsonObject result) {

        AlertDialog dialog = new AlertDialog.Builder(a)
            .setTitle("Временные данные для входа")
            .setMessage(
                "Передайте данные пользователю безопасным способом.\n\n" +
                (result == null ? "Пустой ответ" : result.toString()))
            .setCancelable(false)
            .setPositiveButton("Готово", (d, w) -> users())
            .create();

        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    // ==================== AUDIT ====================

    public void audit(int page, String actor, String event) {
        if (!admin()) {
            home();
            return;
        }

        begin("Журнал аудита", this::home);

        EditText actorField = field("Пользователь", actor,
            InputType.TYPE_CLASS_TEXT);

        EditText eventField = field("Тип события", event,
            InputType.TYPE_CLASS_TEXT);

        a.button("Найти", true).setOnClickListener(v ->
            audit(0, value(actorField), value(eventField)));

        TextView info = a.text("Загрузка...", 14, a.MUTED);

        load(() -> api.request(api.secured().audit(
            page, 20,
            actor.isEmpty() ? null : actor,
            event.isEmpty() ? null : event)), result -> {

            if (result == null || !result.has("content")) {
                info.setText("Нет данных");
                return;
            }

            info.setText("Всего событий: " +
                json(result, "totalElements"));

            List<String> rows = new ArrayList<>();

            for (JsonElement element :
                    result.getAsJsonArray("content")) {

                JsonObject e = element.getAsJsonObject();

                rows.add(
                    json(e, "eventType") + "\n" +
                    json(e, "actorEmail") + "\n" +
                    json(e, "description") + "\n" +
                    json(e, "createdAt"));
            }

            list(rows, i -> new AlertDialog.Builder(a)
                .setTitle("Событие аудита")
                .setMessage(rows.get(i))
                .setPositiveButton("OK", null)
                .show());

            if (page > 0) {
                a.button("Предыдущая страница", false)
                    .setOnClickListener(v ->
                        audit(page - 1, actor, event));
            }

            if (result.has("totalPages") &&
                page + 1 < result.get("totalPages").getAsInt()) {

                a.button("Следующая страница", false)
                    .setOnClickListener(v ->
                        audit(page + 1, actor, event));
            }

        }, info::setText);
    }

    // ==================== CSV ====================

    public void csv() {
        begin("Импорт и экспорт CSV", this::home);

        a.text("Обмен данными с информационной системой",
            14, a.MUTED);

        a.button("Экспортировать заказы", true)
            .setOnClickListener(v -> {

                int current = generation;

                a.chooseCsv(true, uri -> {
                    if (current != generation) return;

                    load(() -> {
                        try (okhttp3.ResponseBody body =
                                api.request(api.secured().exportCsv())) {

                            if (body == null) {
                                throw new java.io.IOException(
                                    "Сервер не вернул файл");
                            }

                            try (java.io.InputStream in = body.byteStream();
                                 java.io.OutputStream out =
                                    a.getContentResolver()
                                        .openOutputStream(uri, "wt")) {

                                if (out == null) {
                                    throw new java.io.IOException(
                                        "Не удалось открыть файл");
                                }

                                byte[] buffer = new byte[8192];
                                int n;

                                while ((n = in.read(buffer)) != -1) {
                                    out.write(buffer, 0, n);
                                }
                            }
                        }

                        return true;

                    }, result -> toast("CSV сохранён"), this::error);
                });
            });

        if (canEdit()) {
            a.button("Выбрать CSV для импорта", false)
                .setOnClickListener(v -> {

                    int current = generation;

                    a.chooseCsv(false, uri -> {
                        if (current != generation) return;

                        load(() -> readCsv(uri),
                            this::previewCsv, this::error);
                    });
                });
        }

        a.text("Импорт выполняется в режиме CREATE_ONLY. " +
            "Перед сохранением сервер проверяет содержимое файла.",
            14, a.MUTED);
    }

    private byte[] readCsv(android.net.Uri uri) throws Exception {

        try (java.io.InputStream in =
                a.getContentResolver().openInputStream(uri);
             java.io.ByteArrayOutputStream out =
                new java.io.ByteArrayOutputStream()) {

            if (in == null) {
                throw new java.io.IOException("Файл недоступен");
            }

            byte[] buffer = new byte[8192];
            int n;

            while ((n = in.read(buffer)) != -1) {

                if (out.size() + n > 10 * 1024 * 1024) {
                    throw new java.io.IOException(
                        "Максимальный размер файла — 10 МБ");
                }

                out.write(buffer, 0, n);
            }

            return out.toByteArray();
        }
    }

    private okhttp3.MultipartBody.Part csvPart(byte[] bytes) {

        okhttp3.RequestBody body = okhttp3.RequestBody.create(
            okhttp3.MediaType.parse("text/csv"), bytes);

        return okhttp3.MultipartBody.Part.createFormData(
            "file", "orders.csv", body);
    }

    private void previewCsv(byte[] bytes) {

        begin("Проверка CSV", this::csv);

        TextView info = a.text(
            "Проверка содержимого файла...", 14, a.MUTED);

        load(() -> api.request(api.secured().previewCsv(
            "CREATE_ONLY", csvPart(bytes))), result -> {

            if (result == null) {
                info.setText("Нет ответа сервера");
                return;
            }

            info.setText("Проверка завершена");

            metric("Корректные строки", json(result, "validCount"));
            metric("Ошибки", json(result, "errorCount"));

            if (result.has("errors")) {
                a.text(result.get("errors").toString(),
                    14, a.MUTED);
            }

            if (result.has("sample")) {
                a.title("Предварительный просмотр", 20);
                a.text(result.get("sample").toString(),
                    14, a.WHITE);
            }

            if (!result.has("validCount") ||
                result.get("validCount").getAsInt() == 0) return;

            if (!result.has("errorCount") ||
                result.get("errorCount").getAsInt() != 0) {
                a.text("Исправьте ошибки перед импортом.",
                    15, a.ACCENT);
                return;
            }

            Button apply = a.button("Импортировать заказы", true);

            apply.setOnClickListener(v -> confirm(
                "Добавить проверенные записи в базу данных?", () -> {

                    apply.setEnabled(false);

                    load(() -> api.request(api.secured().applyCsv(
                        "CREATE_ONLY", csvPart(bytes))), response -> {

                        begin("Результат импорта", this::csv);

                        metric("Добавлено",
                            json(response, "successful"));

                        metric("Ошибок",
                            json(response, "failed"));

                        if (response.has("errors")) {
                            a.text(response.get("errors").toString(),
                                14, a.MUTED);
                        }

                    }, err -> {
                        apply.setEnabled(true);
                        error(err);
                    });
                }));

        }, info::setText);
    }
}
