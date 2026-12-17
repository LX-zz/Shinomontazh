package ru.mirea.shinomontazh.android.net;

import android.content.Context;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;

import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import ru.mirea.shinomontazh.android.BuildConfig;
import ru.mirea.shinomontazh.android.model.AuthModels.*;
import ru.mirea.shinomontazh.android.security.Session;

public final class ApiClient {

    private static ApiClient instance;

    private final Session session;
    private final ShinomontazhApi publicApi;
    private final ShinomontazhApi secureApi;

    public static synchronized ApiClient get(Context context) {
        if (instance == null) {
            instance = new ApiClient(context.getApplicationContext());
        }
        return instance;
    }

    private ApiClient(Context context) {
        session = new Session(context);

        OkHttpClient base = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    Request request = chain.request().newBuilder()
                            .header("X-Client-Type", "NATIVE")
                            .header("X-Request-ID", UUID.randomUUID().toString())
                            .build();
                    return chain.proceed(request);
                })
                .build();

        publicApi = create(base);

        OkHttpClient secured = base.newBuilder()
                .readTimeout(250, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    Request.Builder builder = chain.request().newBuilder();
                    String token = session.access();

                    if (token != null) {
                        builder.header("Authorization", "Bearer " + token);
                    }

                    return chain.proceed(builder.build());
                })
                .authenticator((route, response) -> {

                    if (response.priorResponse() != null) {
                        session.clear();
                        return null;
                    }

                    synchronized (session) {
                        String current = session.access();
                        String previous =
                                response.request().header("Authorization");

                        if (current == null) return null;

                        if (("Bearer " + current).equals(previous)) {
                            try {
                                if (!refreshSession()) return null;
                            } catch (Exception e) {
                                session.clear();
                                return null;
                            }
                        }

                        current = session.access();

                        if (current == null) return null;

                        return response.request().newBuilder()
                                .header("Authorization", "Bearer " + current)
                                .build();
                    }
                })
                .build();

        secureApi = create(secured);
    }

    private ShinomontazhApi create(OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ShinomontazhApi.class);
    }

    private static <T> T execute(Call<T> call) throws IOException {
        Response<T> response = call.execute();

        if (!response.isSuccessful()) {
            if (response.errorBody() != null) {
                response.errorBody().close();
            }

            switch (response.code()) {
                case 400:
                    throw new IOException("Проверьте введённые данные");
                case 401:
                    throw new IOException("Неверные данные или сессия истекла");
                case 403:
                    throw new IOException("Недостаточно прав доступа");
                case 409:
                    throw new IOException("Конфликт изменений. Обновите данные");
                case 429:
                    throw new IOException("Слишком много попыток");
                default:
                    throw new IOException("Ошибка сервера: " + response.code());
            }
        }

        return response.body();
    }

    private boolean refreshSession() throws Exception {
        synchronized (session) {
            String refresh = session.refresh();

            if (refresh == null) {
                session.clear();
                return false;
            }

            try {
                TokenResponse tokens = execute(
                        publicApi.refresh(new RefreshRequest(refresh)));

                if (tokens == null) {
                    throw new IOException("Пустой ответ сервера");
                }

                session.save(tokens.accessToken, tokens.refreshToken);
                return true;

            } catch (Exception e) {
                session.clear();
                throw e;
            }
        }
    }

    public UserView login(String email, String password) throws Exception {
        TokenResponse tokens = execute(
                publicApi.login(new LoginRequest(email, password)));

        if (tokens == null) {
            throw new IOException("Пустой ответ сервера");
        }

        session.save(tokens.accessToken, tokens.refreshToken);
        return me();
    }

    public UserView restore() throws Exception {
        if (session.access() != null) return me();
        if (!refreshSession()) return null;
        return me();
    }

    public UserView me() throws IOException {
        UserView user = execute(secureApi.me());

        if (user == null) {
            throw new IOException("Не удалось получить профиль");
        }

        return user;
    }

    public void logout() throws Exception {
        try {
            String refresh = session.refresh();

            if (refresh != null) {
                ResponseBody body = execute(
                        publicApi.logout(new RefreshRequest(refresh)));
                if (body != null) body.close();
            }
        } finally {
            session.clear();
        }
    }

    public void changePassword(String oldPassword, String newPassword)
            throws Exception {

        ResponseBody body = execute(secureApi.password(
                new ChangePasswordRequest(oldPassword, newPassword)));

        if (body != null) body.close();

        session.clear();
    }

    public ShinomontazhApi secured() {
        return secureApi;
    }

    public <T> T request(Call<T> call) throws IOException {
        return execute(call);
    }
}
