package ro.scd.packagetracking;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ro.scd.packagetracking.repository.CourierRepository;
import ro.scd.packagetracking.repository.CustomerRepository;
import ro.scd.packagetracking.repository.DeliveryRepository;
import ro.scd.packagetracking.repository.NotificationRepository;
import ro.scd.packagetracking.repository.ParcelRepository;
import ro.scd.packagetracking.repository.PaymentRepository;
import ro.scd.packagetracking.repository.TrackingEventRepository;
import ro.scd.packagetracking.repository.VehicleRepository;
import ro.scd.packagetracking.repository.WarehouseRepository;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end flow through the REST API against an in-memory database. */
@SpringBootTest
@AutoConfigureMockMvc
class ParcelFlowIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired NotificationRepository notifications;
    @Autowired PaymentRepository payments;
    @Autowired DeliveryRepository deliveries;
    @Autowired TrackingEventRepository events;
    @Autowired ParcelRepository parcels;
    @Autowired CustomerRepository customers;
    @Autowired CourierRepository couriers;
    @Autowired VehicleRepository vehicles;
    @Autowired WarehouseRepository warehouses;

    long senderId, recipientId, warehouseId;

    @BeforeEach
    void setUp() throws Exception {
        notifications.deleteAll();
        payments.deleteAll();
        deliveries.deleteAll();
        events.deleteAll();
        parcels.deleteAll();
        couriers.deleteAll();
        vehicles.deleteAll();
        customers.deleteAll();
        warehouses.deleteAll();

        senderId = create("/api/customers", """
                {"name":"Ana","email":"ana@test.ro","phone":"0700","address":"Str 1","city":"Cluj"}""");
        recipientId = create("/api/customers", """
                {"name":"Bogdan","email":"bogdan@test.ro","phone":"0701","address":"Str 2","city":"Iasi"}""");
        warehouseId = create("/api/warehouses", """
                {"name":"Depozit","city":"Cluj","address":"Str Depozit 1"}""");
        create("/api/couriers", """
                {"name":"Curier","phone":"0711","status":"AVAILABLE"}""");
        create("/api/vehicles", """
                {"plateNumber":"CJ-01-TST","type":"VAN","capacityKg":100,"active":true}""");
    }

    private long create(String url, String body) throws Exception {
        MvcResult r = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("id").asLong();
    }

    private JsonNode createParcel(double kg) throws Exception {
        String body = """
                {"description":"Test","weightKg":%s,"senderId":%d,"recipientId":%d,"originWarehouseId":%d,
                 "destinationAddress":"Str 2","destinationCity":"Iasi"}""".formatted(kg, senderId, recipientId, warehouseId);
        MvcResult r = mvc.perform(post("/api/packages").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }

    private void setStatus(long id, String status, int expected) throws Exception {
        mvc.perform(post("/api/packages/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}")).andExpect(status().is(expected));
    }

    @Test
    void fullLifecycleCreatesTimelineAndNotifications() throws Exception {
        JsonNode parcel = createParcel(4);
        long id = parcel.get("id").asLong();
        String tracking = parcel.get("trackingNumber").asText();
        // 10 + 4 * 2.5
        mvc.perform(get("/api/packages/" + id)).andExpect(jsonPath("$.price").value(20.0));

        mvc.perform(post("/api/packages/" + id + "/assign")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ASSIGNED")))
                .andExpect(jsonPath("$.courierName", is("Curier")))
                .andExpect(jsonPath("$.vehiclePlate", is("CJ-01-TST")));

        setStatus(id, "IN_TRANSIT", 200);
        setStatus(id, "OUT_FOR_DELIVERY", 200);
        setStatus(id, "DELIVERED", 200);

        mvc.perform(get("/api/packages/track/" + tracking.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.progress", is(100)))
                .andExpect(jsonPath("$.timeline", hasSize(5)))
                .andExpect(jsonPath("$.delivery.courierName", is("Curier")));

        // sender + recipient get one notification per change (5 changes)
        mvc.perform(get("/api/customers/" + senderId + "/notifications"))
                .andExpect(jsonPath("$", hasSize(5)));
        mvc.perform(get("/api/customers/" + recipientId + "/notifications"))
                .andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void invalidTransitionIsRejectedWithConflict() throws Exception {
        long id = createParcel(1).get("id").asLong();
        setStatus(id, "DELIVERED", 409);
    }

    @Test
    void paymentOnlyOnceAndWithCorrectAmount() throws Exception {
        long id = createParcel(2).get("id").asLong(); // price 15.00
        mvc.perform(post("/api/packages/" + id + "/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CARD\",\"amount\":99}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/packages/" + id + "/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CARD\"}")).andExpect(status().isCreated());
        mvc.perform(post("/api/packages/" + id + "/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CASH\"}")).andExpect(status().isConflict());
        mvc.perform(get("/api/packages/" + id)).andExpect(jsonPath("$.paid", is(true)));
    }

    @Test
    void vehicleCapacityIsEnforced() throws Exception {
        long id = createParcel(150).get("id").asLong(); // vehicle holds 100 kg
        mvc.perform(post("/api/packages/" + id + "/assign")).andExpect(status().isConflict());
    }

    @Test
    void searchFiltersByStatusAndCity() throws Exception {
        long id = createParcel(1).get("id").asLong();
        createParcel(1);
        mvc.perform(post("/api/packages/" + id + "/assign")).andExpect(status().isOk());

        mvc.perform(get("/api/packages/search").param("status", "ASSIGNED"))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/packages/search").param("city", "ias"))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/packages/search").param("city", "xyz"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void onlyCreatedParcelsCanBeDeleted() throws Exception {
        long id = createParcel(1).get("id").asLong();
        mvc.perform(post("/api/packages/" + id + "/assign")).andExpect(status().isOk());
        mvc.perform(delete("/api/packages/" + id)).andExpect(status().isConflict());
        setStatus(id, "CANCELLED", 200);
        mvc.perform(delete("/api/packages/" + id)).andExpect(status().isNoContent());
    }

    @Test
    void validationAndNotFound() throws Exception {
        mvc.perform(post("/api/packages").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/packages/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/packages/track/PT-NOTEXIST")).andExpect(status().isNotFound());
    }

    @Test
    void chatbotFallsBackToRuleBasedAnswerWhenOllamaIsDown() throws Exception {
        JsonNode parcel = createParcel(1);
        String tn = parcel.get("trackingNumber").asText();
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Unde este coletul " + tn + "?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiAvailable", is(false)))
                .andExpect(jsonPath("$.trackingNumber", is(tn)));
    }

    @Test
    void statsReflectData() throws Exception {
        createParcel(1);
        mvc.perform(get("/api/stats"))
                .andExpect(jsonPath("$.totalParcels", is(1)))
                .andExpect(jsonPath("$.byStatus.CREATED", is(1)));
    }
}
