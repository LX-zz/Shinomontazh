package ru.mirea.shinomontazh.android.net;

import ru.mirea.shinomontazh.android.model.AuthModels.*;

import retrofit2.Call;
import java.util.List;
import com.google.gson.JsonObject;
import ru.mirea.shinomontazh.android.model.BusinessModels.*;
import retrofit2.http.*;
import okhttp3.ResponseBody;

public interface ShinomontazhApi {

    @POST("auth/login")
    Call<TokenResponse> login(@Body LoginRequest request);

    @POST("auth/refresh")
    Call<TokenResponse> refresh(@Body RefreshRequest request);

    @POST("auth/logout")
    Call<ResponseBody> logout(@Body RefreshRequest request);

    @GET("auth/me")
    Call<UserView> me();

    @PUT("auth/password")
    Call<ResponseBody> password(@Body ChangePasswordRequest request);

    @GET("orders/search")
    Call<OrderPage> searchOrders(
        @Query("query") String query,
        @Query("status") String status,
        @Query("archived") boolean archived,
        @Query("page") int page,
        @Query("size") int size
    );

    @GET("orders/{id}")
    Call<Order> order(@Path("id") int id);

    @POST("orders")
    Call<Order> createOrder(@Body JsonObject request);

    @PUT("orders/{id}")
    Call<Order> updateOrder(
        @Path("id") int id,
        @Body JsonObject request
    );

    @DELETE("orders/uuid/{uuid}")
    Call<Order> archiveOrder(@Path("uuid") String uuid);

    @POST("orders/uuid/{uuid}/restore")
    Call<Order> restoreOrder(@Path("uuid") String uuid);

    @GET("clients")
    Call<List<Client>> clients();

    @POST("clients")
    Call<Client> createClient(@Body JsonObject request);

    @PUT("clients/{id}")
    Call<Client> updateClient(
        @Path("id") int id,
        @Body JsonObject request
    );

    @GET("analytics/summary")
    Call<Summary> summary();

    @GET("analytics/forecast")
    Call<JsonObject> forecast(@Query("demo") boolean demo);

    @GET("orders/uuid/{uuid}/payment")
    Call<JsonObject> paymentStatus(@Path("uuid") String uuid);

    @POST("orders/uuid/{uuid}/payment")
    Call<JsonObject> createPayment(@Path("uuid") String uuid);

    @GET("orders/uuid/{uuid}/notes")
    Call<List<JsonObject>> notes(@Path("uuid") String uuid);

    @POST("orders/uuid/{uuid}/notes")
    Call<JsonObject> addNote(
        @Path("uuid") String uuid,
        @Body JsonObject body);

    @PUT("orders/uuid/{uuid}/notes/{noteId}")
    Call<JsonObject> updateNote(
        @Path("uuid") String uuid,
        @Path("noteId") long noteId,
        @Body JsonObject body);

    @DELETE("orders/uuid/{uuid}/notes/{noteId}")
    Call<Void> deleteNote(
        @Path("uuid") String uuid,
        @Path("noteId") long noteId);

    @POST("orders/bulk")
    Call<JsonObject> bulk(@Body JsonObject body);

    @PATCH("clients/{id}/active")
    Call<JsonObject> clientActive(
        @Path("id") int id,
        @Body JsonObject body);

    @GET("admin/users")
    Call<List<UserView>> users();

    @POST("admin/users")
    Call<JsonObject> createUser(@Body JsonObject body);

    @PUT("admin/users/{id}")
    Call<UserView> updateUser(
        @Path("id") int id,
        @Body JsonObject body);

    @PATCH("admin/users/{id}/role")
    Call<UserView> userRole(
        @Path("id") int id,
        @Body JsonObject body);

    @PATCH("admin/users/{id}/enabled")
    Call<UserView> userEnabled(
        @Path("id") int id,
        @Body JsonObject body);

    @POST("admin/users/{id}/reset-password")
    Call<JsonObject> resetPassword(@Path("id") int id);

    @GET("admin/audit")
    Call<JsonObject> audit(
        @Query("page") int page,
        @Query("size") int size,
        @Query("actor") String actor,
        @Query("eventType") String eventType);

    @Streaming
    @GET("orders/export")
    Call<ResponseBody> exportCsv();

    @Multipart
    @POST("orders/import/preview")
    Call<JsonObject> previewCsv(
        @Query("mode") String mode,
        @Part okhttp3.MultipartBody.Part file);

    @Multipart
    @POST("orders/import/apply")
    Call<JsonObject> applyCsv(
        @Query("mode") String mode,
        @Part okhttp3.MultipartBody.Part file);
}
