package ro.scd.packagetracking.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import ro.scd.packagetracking.dto.AssignRequest;
import ro.scd.packagetracking.dto.ParcelRequest;
import ro.scd.packagetracking.dto.ParcelResponse;
import ro.scd.packagetracking.dto.PaymentRequest;
import ro.scd.packagetracking.dto.StatusUpdateRequest;
import ro.scd.packagetracking.model.Courier;
import ro.scd.packagetracking.model.CourierStatus;
import ro.scd.packagetracking.model.Customer;
import ro.scd.packagetracking.model.ParcelStatus;
import ro.scd.packagetracking.model.PaymentMethod;
import ro.scd.packagetracking.model.Vehicle;
import ro.scd.packagetracking.model.VehicleType;
import ro.scd.packagetracking.model.Warehouse;
import ro.scd.packagetracking.repository.CourierRepository;
import ro.scd.packagetracking.repository.CustomerRepository;
import ro.scd.packagetracking.repository.VehicleRepository;
import ro.scd.packagetracking.repository.WarehouseRepository;
import ro.scd.packagetracking.service.ParcelService;

import java.time.LocalDate;

/**
 * Inserts a small, consistent data set through the normal service layer (so timelines, notifications and
 * deliveries are created exactly as they would be by a real user). Runs only on an empty database.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private final CustomerRepository customers;
    private final CourierRepository couriers;
    private final VehicleRepository vehicles;
    private final WarehouseRepository warehouses;
    private final ParcelService parcels;

    @Value("${app.seed-demo-data:true}")
    private boolean enabled;

    @Override
    public void run(String... args) {
        if (!enabled || customers.count() > 0) {
            return;
        }

        Customer ana = customer("Ana Popescu", "ana.popescu@example.com", "0721000001", "Str. Florilor 12", "Cluj-Napoca");
        Customer bogdan = customer("Bogdan Ionescu", "bogdan.ionescu@example.com", "0721000002", "Bd. Unirii 45", "București");
        Customer carmen = customer("Carmen Dumitru", "carmen.dumitru@example.com", "0721000003", "Str. Libertății 7", "Timișoara");
        Customer dan = customer("Dan Munteanu", "dan.munteanu@example.com", "0721000004", "Str. Mare 101", "Iași");
        Customer elena = customer("Elena Radu", "elena.radu@example.com", "0721000005", "Aleea Parcului 3", "Brașov");

        Warehouse cluj = warehouse("Depozit Cluj", "Cluj-Napoca", "Str. Fabricii 20");
        Warehouse buc = warehouse("Depozit București", "București", "Șos. Odăii 100");
        Warehouse tim = warehouse("Depozit Timișoara", "Timișoara", "Calea Aradului 55");

        Courier c1 = courier("Mihai Stan", "0731000001", "mihai.stan@example.com", CourierStatus.AVAILABLE);
        Courier c2 = courier("Ioana Vasile", "0731000002", "ioana.vasile@example.com", CourierStatus.AVAILABLE);
        courier("Radu Pavel", "0731000003", "radu.pavel@example.com", CourierStatus.OFF_DUTY);

        vehicle("CJ-10-ABC", VehicleType.VAN, 800);
        vehicle("B-22-XYZ", VehicleType.VAN, 1000);
        vehicle("TM-05-SCT", VehicleType.SCOOTER, 25);
        Vehicle bike = vehicle("CJ-99-BKE", VehicleType.BIKE, 15);
        bike.setActive(false);
        vehicles.save(bike);

        // 1. delivered and paid
        ParcelResponse p1 = parcel("Laptop", 2.4, ana, bogdan, cluj, "Bd. Unirii 45", "București", LocalDate.now().plusDays(1));
        walk(p1, ParcelStatus.IN_TRANSIT, ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.DELIVERED);
        parcels.pay(p1.id(), new PaymentRequest(PaymentMethod.CARD, null));

        // 2. out for delivery
        ParcelResponse p2 = parcel("Cărți (set 5)", 3.1, bogdan, carmen, buc, "Str. Libertății 7", "Timișoara", LocalDate.now().plusDays(2));
        walk(p2, ParcelStatus.IN_TRANSIT, ParcelStatus.OUT_FOR_DELIVERY);
        parcels.pay(p2.id(), new PaymentRequest(PaymentMethod.TRANSFER, null));

        // 3. in transit
        ParcelResponse p3 = parcel("Bicicletă pliabilă", 14.5, carmen, dan, tim, "Str. Mare 101", "Iași", LocalDate.now().plusDays(3));
        walk(p3, ParcelStatus.IN_TRANSIT);

        // 4. assigned only
        ParcelResponse p4 = parcel("Cadou aniversare", 0.8, dan, elena, cluj, "Aleea Parcului 3", "Brașov", LocalDate.now().plusDays(2));
        walk(p4);

        // 5. just created
        parcel("Documente contract", 0.2, elena, ana, buc, "Str. Florilor 12", "Cluj-Napoca", LocalDate.now().plusDays(3));

        // 6. failed delivery
        ParcelResponse p6 = parcel("Monitor 27\"", 6.2, ana, dan, cluj, "Str. Mare 101", "Iași", LocalDate.now().plusDays(1));
        walk(p6, ParcelStatus.IN_TRANSIT, ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.FAILED);

        // 7. overdue (expected yesterday, still in transit) -> triggers the scheduled alert
        ParcelResponse p7 = parcel("Piese de schimb", 4.0, bogdan, ana, buc, "Str. Florilor 12", "Cluj-Napoca", LocalDate.now().minusDays(1));
        walk(p7, ParcelStatus.IN_TRANSIT);

        log.info("Demo data inserted ({} customers, {} parcels)", customers.count(), parcels.findAll().size());
    }

    private void walk(ParcelResponse p, ParcelStatus... steps) {
        parcels.assign(p.id(), new AssignRequest(null, null, null));
        for (ParcelStatus s : steps) {
            parcels.updateStatus(p.id(), new StatusUpdateRequest(s, null, null));
        }
    }

    private ParcelResponse parcel(String description, double kg, Customer from, Customer to, Warehouse origin,
                                  String address, String city, LocalDate expected) {
        return parcels.create(new ParcelRequest(description, kg, from.getId(), to.getId(), origin.getId(),
                address, city, expected));
    }

    private Customer customer(String name, String email, String phone, String address, String city) {
        Customer c = new Customer();
        c.setName(name);
        c.setEmail(email);
        c.setPhone(phone);
        c.setAddress(address);
        c.setCity(city);
        return customers.save(c);
    }

    private Warehouse warehouse(String name, String city, String address) {
        Warehouse w = new Warehouse();
        w.setName(name);
        w.setCity(city);
        w.setAddress(address);
        return warehouses.save(w);
    }

    private Courier courier(String name, String phone, String email, CourierStatus status) {
        Courier c = new Courier();
        c.setName(name);
        c.setPhone(phone);
        c.setEmail(email);
        c.setStatus(status);
        return couriers.save(c);
    }

    private Vehicle vehicle(String plate, VehicleType type, double capacity) {
        Vehicle v = new Vehicle();
        v.setPlateNumber(plate);
        v.setType(type);
        v.setCapacityKg(capacity);
        return vehicles.save(v);
    }
}
