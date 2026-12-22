package com.ilyas.pharma;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ilyas.pharma.common.ApiException;
import com.ilyas.pharma.order.OrderService;
import com.ilyas.pharma.pharmacy.StockRepository;
import com.ilyas.pharma.user.Role;
import com.ilyas.pharma.user.AccountService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** End-to-end over HTTP, with real security, database and migrations. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {
    private static final String PASSWORD = "test-password-123";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountService accounts;
    @Autowired OrderService orderService;
    @Autowired StockRepository stock;

    private String admin;
    private String pharmacist;
    private String patient;
    private String courier;
    private long patientId;
    private long pharmacyId;

    @BeforeEach
    void setUp() throws Exception {
        String run = UUID.randomUUID().toString().substring(0, 8);
        accounts.create("admin" + run + "@t.test", PASSWORD, "Admin", Role.ADMIN, null);
        admin = login("admin" + run);
        pharmacyId = post(admin, "/api/admin/pharmacies",
                "{\"name\":\"P\",\"city\":\"Casablanca\",\"address\":\"x\",\"latitude\":33.59,\"longitude\":-7.62,\"onDuty\":true}",
                201).get("id").asLong();
        post(admin, "/api/admin/pharmacies/" + pharmacyId + "/pharmacists", account("ph" + run), 201);
        post(admin, "/api/admin/couriers", "{\"coolBag\":true,\"account\":" + account("co" + run) + "}", 201);
        pharmacist = login("ph" + run);
        courier = login("co" + run);
        patientId = accounts.create("pa" + run + "@t.test", PASSWORD, "Patient", Role.PATIENT, null).getId();
        patient = login("pa" + run);
    }

    @Test
    void prescriptionOrderGoesFromPlacementToDelivery() throws Exception {
        long insulin = medicine(true, true, 3);
        courierStatus(true);

        JsonNode order = placeOrder(insulin, 2, 201);
        long id = order.get("id").asLong();
        assertEquals("AWAITING_PRESCRIPTION", order.get("status").asText());
        assertEquals(1, quantity(insulin));

        // The pharmacist cannot accept before the prescription is there.
        post(pharmacist, "/api/pharmacist/orders/" + id + "/accept", "{}", 409);

        upload(id, "not a pdf".getBytes(), 400);
        upload(id, "%PDF-1.4 demo".getBytes(), 200);
        post(pharmacist, "/api/pharmacist/orders/" + id + "/accept", "{}", 200);
        JsonNode ready = post(pharmacist, "/api/pharmacist/orders/" + id + "/ready", "{}", 200);
        assertEquals("ASSIGNED", ready.get("status").asText());
        assertEquals(true, ready.get("deliveryCode").isNull()); // staff never see the code

        post(courier, "/api/courier/orders/" + id + "/pickup", "{}", 200);
        String code = order.get("deliveryCode").asText();
        String wrong = code.equals("000000") ? "111111" : "000000";
        post(courier, "/api/courier/orders/" + id + "/deliver", "{\"code\":\"" + wrong + "\"}", 400);
        JsonNode done = post(courier, "/api/courier/orders/" + id + "/deliver", "{\"code\":\"" + code + "\"}", 200);
        assertEquals("DELIVERED", done.get("status").asText());
    }

    @Test
    void codeIsLockedAfterFiveWrongAttempts() throws Exception {
        long medicine = medicine(false, false, 1);
        courierStatus(true);
        JsonNode order = placeOrder(medicine, 1, 201);
        long id = order.get("id").asLong();
        post(pharmacist, "/api/pharmacist/orders/" + id + "/accept", "{}", 200);
        post(pharmacist, "/api/pharmacist/orders/" + id + "/ready", "{}", 200);
        post(courier, "/api/courier/orders/" + id + "/pickup", "{}", 200);

        String code = order.get("deliveryCode").asText();
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            post(courier, "/api/courier/orders/" + id + "/deliver", "{\"code\":\"" + wrong + "\"}", 400);
        }
        post(courier, "/api/courier/orders/" + id + "/deliver", "{\"code\":\"" + code + "\"}", 403);
    }

    @Test
    void cancellingGivesTheStockBack() throws Exception {
        long medicine = medicine(false, false, 2);
        long id = placeOrder(medicine, 2, 201).get("id").asLong();
        placeOrder(medicine, 1, 409);
        post(patient, "/api/orders/" + id + "/cancel", "{}", 200);
        assertEquals(2, quantity(medicine));
    }

    @Test
    void concurrentOrdersNeverOversell() throws Exception {
        long medicine = medicine(false, false, 5);
        AtomicInteger accepted = new AtomicInteger();
        var attempts = IntStream.range(0, 20).mapToObj(i -> CompletableFuture.runAsync(() -> {
            try {
                orderService.place(patientId, pharmacyId, "addr", 33.59, -7.62,
                        List.of(new OrderService.Item(medicine, 1)));
                accepted.incrementAndGet();
            } catch (ApiException expected) {
                // out of stock
            }
        })).toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(attempts).join();

        assertEquals(5, accepted.get());
        assertEquals(0, quantity(medicine));
    }

    @Test
    void accessIsRestrictedByRoleAndOwner() throws Exception {
        long medicine = medicine(false, false, 2);
        long id = placeOrder(medicine, 1, 201).get("id").asLong();

        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders").header("Authorization", "Bearer forged.token.value"))
                .andExpect(status().isUnauthorized());
        post(patient, "/api/admin/medicines", "{\"name\":\"x\"}", 403);

        String other = json.readTree(mvc.perform(request(HttpMethod.POST, "/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + UUID.randomUUID() + "@t.test\",\"password\":\"" + PASSWORD
                                + "\",\"fullName\":\"Other\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("PATIENT"))
                .andReturn().getResponse().getContentAsString()).get("token").asText();
        mvc.perform(get("/api/orders/" + id).header("Authorization", "Bearer " + other))
                .andExpect(status().isNotFound());
    }

    @Test
    void publicSearchFindsNearbyPharmacyWithStock() throws Exception {
        long medicine = medicine(false, false, 2);
        mvc.perform(get("/api/pharmacies/nearby").param("lat", "33.59").param("lon", "-7.62")
                        .param("medicineId", String.valueOf(medicine)).param("onDutyOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(pharmacyId));
        mvc.perform(get("/api/pharmacies/nearby").param("lat", "34.02").param("lon", "-6.84"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    // --- helpers ---

    private String account(String name) {
        return "{\"email\":\"" + name + "@t.test\",\"password\":\"" + PASSWORD + "\",\"fullName\":\"N\"}";
    }

    private String login(String name) throws Exception {
        return post(null, "/api/auth/login",
                "{\"email\":\"" + name + "@t.test\",\"password\":\"" + PASSWORD + "\"}", 200).get("token").asText();
    }

    private JsonNode post(String token, String url, String body, int expected) throws Exception {
        return send(HttpMethod.POST, token, url, body, expected);
    }

    private JsonNode send(HttpMethod method, String token, String url, String body, int expected) throws Exception {
        var req = request(method, url).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) req.header("Authorization", "Bearer " + token);
        String response = mvc.perform(req).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return response.isEmpty() ? null : json.readTree(response);
    }

    private long medicine(boolean prescription, boolean coldChain, int quantity) throws Exception {
        long id = post(admin, "/api/admin/medicines", "{\"name\":\"M\",\"prescriptionRequired\":" + prescription
                + ",\"coldChain\":" + coldChain + "}", 201).get("id").asLong();
        send(HttpMethod.PUT, pharmacist, "/api/pharmacist/stock/" + id,
                "{\"quantity\":" + quantity + ",\"price\":20}", 200);
        return id;
    }

    private int quantity(long medicineId) {
        return stock.findByPharmacyIdAndMedicineId(pharmacyId, medicineId).orElseThrow().getQuantity();
    }

    private JsonNode placeOrder(long medicineId, int quantity, int expected) throws Exception {
        return post(patient, "/api/orders", "{\"pharmacyId\":" + pharmacyId
                + ",\"address\":\"Rue 1\",\"latitude\":33.59,\"longitude\":-7.62,\"items\":[{\"medicineId\":"
                + medicineId + ",\"quantity\":" + quantity + "}]}", expected);
    }

    private void courierStatus(boolean available) throws Exception {
        send(HttpMethod.PUT, courier, "/api/courier/status",
                "{\"latitude\":33.59,\"longitude\":-7.62,\"available\":" + available + "}", 200);
    }

    private void upload(long orderId, byte[] content, int expected) throws Exception {
        mvc.perform(multipart("/api/orders/" + orderId + "/prescription")
                        .file(new MockMultipartFile("file", "p.pdf", "application/pdf", content))
                        .header("Authorization", "Bearer " + patient))
                .andExpect(status().is(expected));
    }
}
