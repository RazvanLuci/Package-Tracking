package ro.scd.packagetracking.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.scd.packagetracking.dto.AssignRequest;
import ro.scd.packagetracking.dto.ParcelRequest;
import ro.scd.packagetracking.dto.ParcelResponse;
import ro.scd.packagetracking.dto.PaymentRequest;
import ro.scd.packagetracking.dto.PaymentResponse;
import ro.scd.packagetracking.dto.StatusUpdateRequest;
import ro.scd.packagetracking.dto.TrackingEventDto;
import ro.scd.packagetracking.exception.BadRequestException;
import ro.scd.packagetracking.exception.ConflictException;
import ro.scd.packagetracking.exception.NotFoundException;
import ro.scd.packagetracking.model.Courier;
import ro.scd.packagetracking.model.CourierStatus;
import ro.scd.packagetracking.model.Customer;
import ro.scd.packagetracking.model.Delivery;
import ro.scd.packagetracking.model.DeliveryStatus;
import ro.scd.packagetracking.model.NotificationType;
import ro.scd.packagetracking.model.Parcel;
import ro.scd.packagetracking.model.ParcelStatus;
import ro.scd.packagetracking.model.Payment;
import ro.scd.packagetracking.model.TrackingEvent;
import ro.scd.packagetracking.model.Vehicle;
import ro.scd.packagetracking.model.Warehouse;
import ro.scd.packagetracking.repository.CourierRepository;
import ro.scd.packagetracking.repository.CustomerRepository;
import ro.scd.packagetracking.repository.DeliveryRepository;
import ro.scd.packagetracking.repository.ParcelRepository;
import ro.scd.packagetracking.repository.PaymentRepository;
import ro.scd.packagetracking.repository.TrackingEventRepository;
import ro.scd.packagetracking.repository.VehicleRepository;
import ro.scd.packagetracking.repository.WarehouseRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * Business logic for parcels: CRUD, filtering, courier/vehicle assignment, the status state machine,
 * payments and overdue detection.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParcelService {

    public static final int MAX_ACTIVE_DELIVERIES_PER_COURIER = 5;

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final LocalDateTime MIN_DATE = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime MAX_DATE = LocalDateTime.of(2999, 12, 31, 0, 0);
    private static final EnumSet<ParcelStatus> CLOSED = EnumSet.of(ParcelStatus.DELIVERED, ParcelStatus.CANCELLED);

    private final ParcelRepository parcels;
    private final CustomerRepository customers;
    private final WarehouseRepository warehouses;
    private final CourierRepository couriers;
    private final VehicleRepository vehicles;
    private final DeliveryRepository deliveries;
    private final TrackingEventRepository events;
    private final PaymentRepository payments;
    private final NotificationService notificationService;
    private final ParcelMapper mapper;

    // ------------------------------------------------------------------ CRUD

    @Transactional(readOnly = true)
    public List<ParcelResponse> findAll() {
        return parcels.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ParcelResponse get(Long id) {
        return mapper.toResponse(find(id));
    }

    @Transactional
    public ParcelResponse create(ParcelRequest req) {
        Parcel p = new Parcel();
        apply(p, req);
        p.setTrackingNumber(generateTrackingNumber());
        p.setStatus(ParcelStatus.CREATED);
        p.setCreatedAt(LocalDateTime.now());
        if (p.getExpectedDelivery() == null) {
            p.setExpectedDelivery(LocalDate.now().plusDays(3));
        }
        parcels.save(p);

        addEvent(p, ParcelStatus.CREATED, p.getOriginWarehouse().getCity() + " - " + p.getOriginWarehouse().getName(),
                "Colet înregistrat în depozit");
        notificationService.notifyParties(p, NotificationType.STATUS, statusMessage(p, ParcelStatus.CREATED, null));
        return mapper.toResponse(p);
    }

    @Transactional
    public ParcelResponse update(Long id, ParcelRequest req) {
        Parcel p = find(id);
        if (p.getStatus() != ParcelStatus.CREATED) {
            throw new ConflictException("Un colet poate fi modificat doar în statusul CREATED (curent: " + p.getStatus() + ")");
        }
        apply(p, req);
        return mapper.toResponse(p);
    }

    @Transactional
    public void delete(Long id) {
        Parcel p = find(id);
        if (p.getStatus() != ParcelStatus.CREATED && p.getStatus() != ParcelStatus.CANCELLED) {
            throw new ConflictException("Se pot șterge doar coletele CREATED sau CANCELLED (curent: " + p.getStatus()
                    + "). Anulează coletul dacă nu mai trebuie livrat.");
        }
        parcels.delete(p);
    }

    // ------------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public List<ParcelResponse> search(ParcelStatus status, String city, Long customerId,
                                       LocalDate from, LocalDate to) {
        List<ParcelStatus> statuses = status != null ? List.of(status) : List.of(ParcelStatus.values());
        String cityPattern = (city == null || city.isBlank()) ? "%" : "%" + city.trim().toLowerCase() + "%";
        long customer = customerId != null ? customerId : 0L;
        LocalDateTime fromDate = from != null ? from.atStartOfDay() : MIN_DATE;
        LocalDateTime toDate = to != null ? to.plusDays(1).atStartOfDay() : MAX_DATE;
        return parcels.search(statuses, cityPattern, customer, fromDate, toDate).stream()
                .map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> overdue() {
        return parcels.findOverdue(LocalDate.now(), CLOSED).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> forCustomer(Long customerId) {
        if (!customers.existsById(customerId)) {
            throw new NotFoundException("Clientul " + customerId + " nu există");
        }
        return parcels.findForCustomer(customerId).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<TrackingEventDto> timeline(Long id) {
        find(id);
        return events.findByParcelIdOrderByOccurredAtAscIdAsc(id).stream().map(mapper::toDto).toList();
    }

    // ------------------------------------------------------------------ assignment

    /**
     * Assigns the parcel to a courier and a vehicle (creating a Delivery). If the request does not name a
     * courier or a vehicle, the server picks the least loaded available courier and the vehicle with the
     * smallest remaining capacity that still fits the parcel.
     */
    @Transactional
    public ParcelResponse assign(Long id, AssignRequest req) {
        Parcel p = find(id);
        if (p.getStatus() != ParcelStatus.CREATED && p.getStatus() != ParcelStatus.FAILED) {
            throw new ConflictException("Coletul poate fi atribuit doar din statusul CREATED sau FAILED (curent: "
                    + p.getStatus() + ")");
        }

        Courier courier = (req != null && req.courierId() != null) ? checkedCourier(req.courierId()) : pickCourier();
        Vehicle vehicle = (req != null && req.vehicleId() != null)
                ? checkedVehicle(req.vehicleId(), p.getWeightKg())
                : pickVehicle(p.getWeightKg());

        Delivery d = new Delivery();
        d.setParcel(p);
        d.setCourier(courier);
        d.setVehicle(vehicle);
        d.setScheduledAt(req != null && req.scheduledAt() != null ? req.scheduledAt() : LocalDateTime.now().plusHours(2));
        d.setStatus(DeliveryStatus.SCHEDULED);
        deliveries.save(d);

        p.setStatus(ParcelStatus.ASSIGNED);
        addEvent(p, ParcelStatus.ASSIGNED, p.getOriginWarehouse().getCity(),
                "Atribuit curierului " + courier.getName() + " (vehicul " + vehicle.getPlateNumber() + ")");
        notificationService.notifyParties(p, NotificationType.STATUS,
                statusMessage(p, ParcelStatus.ASSIGNED, courier.getName()));
        return mapper.toResponse(p);
    }

    // ------------------------------------------------------------------ status machine

    @Transactional
    public ParcelResponse updateStatus(Long id, StatusUpdateRequest req) {
        Parcel p = find(id);
        ParcelStatus next = req.status();

        if (next == ParcelStatus.ASSIGNED) {
            throw new ConflictException("Pentru statusul ASSIGNED folosește operația de atribuire (/assign)");
        }
        if (!p.getStatus().canTransitionTo(next)) {
            throw new ConflictException("Tranziție nepermisă: " + p.getStatus() + " -> " + next
                    + ". Permise: " + p.getStatus().allowedNext());
        }

        p.setStatus(next);
        Optional<Delivery> delivery = deliveries.findFirstByParcelIdOrderByIdDesc(id);
        LocalDateTime now = LocalDateTime.now();

        switch (next) {
            case IN_TRANSIT:
            case OUT_FOR_DELIVERY:
                delivery.ifPresent(d -> d.setStatus(DeliveryStatus.IN_PROGRESS));
                break;
            case DELIVERED:
                p.setDeliveredAt(now);
                delivery.ifPresent(d -> {
                    d.setStatus(DeliveryStatus.COMPLETED);
                    d.setCompletedAt(now);
                });
                break;
            case FAILED:
                delivery.ifPresent(d -> {
                    d.setStatus(DeliveryStatus.FAILED);
                    d.setCompletedAt(now);
                });
                break;
            case CANCELLED:
                delivery.ifPresent(d -> {
                    if (DeliveryStatus.ACTIVE.contains(d.getStatus())) {
                        d.setStatus(DeliveryStatus.CANCELLED);
                        d.setCompletedAt(now);
                    }
                });
                break;
            default:
                break;
        }

        String location = (req.location() != null && !req.location().isBlank())
                ? req.location().trim() : defaultLocation(p, next);
        addEvent(p, next, location, req.note());
        String courierName = delivery.map(d -> d.getCourier().getName()).orElse(null);
        notificationService.notifyParties(p, NotificationType.STATUS, statusMessage(p, next, courierName));
        return mapper.toResponse(p);
    }

    // ------------------------------------------------------------------ payments

    @Transactional
    public PaymentResponse pay(Long id, PaymentRequest req) {
        Parcel p = find(id);
        if (p.getStatus() == ParcelStatus.CANCELLED) {
            throw new ConflictException("Un colet anulat nu poate fi plătit");
        }
        if (payments.existsByParcelId(id)) {
            throw new ConflictException("Coletul este deja plătit");
        }
        if (req.amount() != null && req.amount().compareTo(p.getPrice()) != 0) {
            throw new BadRequestException("Suma trebuie să fie exact " + p.getPrice() + " RON");
        }

        Payment payment = new Payment();
        payment.setParcel(p);
        payment.setAmount(p.getPrice());
        payment.setMethod(req.method());
        payment.setPaidAt(LocalDateTime.now());
        payments.save(payment);

        notificationService.notifyParties(p, NotificationType.PAYMENT,
                "Plata de " + p.getPrice() + " RON pentru coletul " + p.getTrackingNumber() + " a fost înregistrată.");
        return mapper.toDto(payment);
    }

    // ------------------------------------------------------------------ scheduled job

    /** Called periodically by {@link OverdueScheduler}. Returns how many new alerts were sent. */
    @Transactional
    public int notifyOverdueParcels() {
        int sent = 0;
        for (Parcel p : parcels.findOverdue(LocalDate.now(), CLOSED)) {
            // one alert per parcel is enough
            if (!notificationService.hasAlert(p.getId(), NotificationType.OVERDUE)) {
                notificationService.notifyParties(p, NotificationType.OVERDUE,
                        "Coletul " + p.getTrackingNumber() + " a depășit data estimată de livrare ("
                                + p.getExpectedDelivery() + ").");
                sent++;
            }
        }
        if (sent > 0) {
            log.info("Overdue check: {} new alert(s) sent", sent);
        }
        return sent;
    }

    // ------------------------------------------------------------------ helpers

    private Parcel find(Long id) {
        return parcels.findById(id).orElseThrow(() -> new NotFoundException("Coletul " + id + " nu există"));
    }

    private void apply(Parcel p, ParcelRequest req) {
        Customer sender = customers.findById(req.senderId())
                .orElseThrow(() -> new NotFoundException("Expeditorul " + req.senderId() + " nu există"));
        Customer recipient = customers.findById(req.recipientId())
                .orElseThrow(() -> new NotFoundException("Destinatarul " + req.recipientId() + " nu există"));
        Warehouse warehouse = warehouses.findById(req.originWarehouseId())
                .orElseThrow(() -> new NotFoundException("Depozitul " + req.originWarehouseId() + " nu există"));

        p.setDescription(req.description().trim());
        p.setWeightKg(req.weightKg());
        p.setSender(sender);
        p.setRecipient(recipient);
        p.setOriginWarehouse(warehouse);
        p.setDestinationAddress(req.destinationAddress().trim());
        p.setDestinationCity(req.destinationCity().trim());
        p.setExpectedDelivery(req.expectedDelivery());
        p.setPrice(computePrice(req.weightKg()));
    }

    /** 10 RON base fee + 2.5 RON per kg. */
    static BigDecimal computePrice(double weightKg) {
        return BigDecimal.valueOf(10 + weightKg * 2.5).setScale(2, RoundingMode.HALF_UP);
    }

    private String generateTrackingNumber() {
        String candidate;
        do {
            StringBuilder sb = new StringBuilder("PT-");
            for (int i = 0; i < 8; i++) {
                sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            candidate = sb.toString();
        } while (parcels.existsByTrackingNumber(candidate));
        return candidate;
    }

    private void addEvent(Parcel p, ParcelStatus status, String location, String note) {
        TrackingEvent e = new TrackingEvent();
        e.setParcel(p);
        e.setStatus(status);
        e.setLocation(location);
        e.setNote(note);
        e.setOccurredAt(LocalDateTime.now());
        events.save(e);
    }

    private String defaultLocation(Parcel p, ParcelStatus status) {
        switch (status) {
            case IN_TRANSIT:
            case CANCELLED:
                return p.getOriginWarehouse().getCity();
            default:
                return p.getDestinationCity();
        }
    }

    private String statusMessage(Parcel p, ParcelStatus status, String courierName) {
        String tn = p.getTrackingNumber();
        switch (status) {
            case CREATED:
                return "Coletul " + tn + " a fost înregistrat.";
            case ASSIGNED:
                return "Coletul " + tn + " a fost preluat de curierul " + courierName + ".";
            case IN_TRANSIT:
                return "Coletul " + tn + " este în tranzit.";
            case OUT_FOR_DELIVERY:
                return "Coletul " + tn + " este în curs de livrare.";
            case DELIVERED:
                return "Coletul " + tn + " a fost livrat.";
            case FAILED:
                return "Livrarea coletului " + tn + " a eșuat. Va fi reprogramată.";
            default:
                return "Coletul " + tn + " a fost anulat.";
        }
    }

    private Courier checkedCourier(Long courierId) {
        Courier c = couriers.findById(courierId)
                .orElseThrow(() -> new NotFoundException("Curierul " + courierId + " nu există"));
        if (c.getStatus() != CourierStatus.AVAILABLE) {
            throw new ConflictException("Curierul " + c.getName() + " nu este disponibil (" + c.getStatus() + ")");
        }
        if (activeLoad(c) >= MAX_ACTIVE_DELIVERIES_PER_COURIER) {
            throw new ConflictException("Curierul " + c.getName() + " are deja "
                    + MAX_ACTIVE_DELIVERIES_PER_COURIER + " livrări active");
        }
        return c;
    }

    private Courier pickCourier() {
        return couriers.findByStatus(CourierStatus.AVAILABLE).stream()
                .filter(c -> activeLoad(c) < MAX_ACTIVE_DELIVERIES_PER_COURIER)
                .min(Comparator.comparingLong(this::activeLoad))
                .orElseThrow(() -> new ConflictException("Nu există niciun curier disponibil"));
    }

    private long activeLoad(Courier c) {
        return deliveries.countByCourierIdAndStatusIn(c.getId(), DeliveryStatus.ACTIVE);
    }

    private Vehicle checkedVehicle(Long vehicleId, double weightKg) {
        Vehicle v = vehicles.findById(vehicleId)
                .orElseThrow(() -> new NotFoundException("Vehiculul " + vehicleId + " nu există"));
        if (!v.isActive()) {
            throw new ConflictException("Vehiculul " + v.getPlateNumber() + " este scos din uz");
        }
        if (remainingCapacity(v) < weightKg) {
            throw new ConflictException("Vehiculul " + v.getPlateNumber() + " nu are capacitate suficientă ("
                    + String.format("%.1f", remainingCapacity(v)) + " kg liberi, necesari " + weightKg + " kg)");
        }
        return v;
    }

    private Vehicle pickVehicle(double weightKg) {
        return vehicles.findByActiveTrue().stream()
                .filter(v -> remainingCapacity(v) >= weightKg)
                .min(Comparator.comparingDouble(this::remainingCapacity))
                .orElseThrow(() -> new ConflictException("Nu există niciun vehicul cu capacitate suficientă"));
    }

    private double remainingCapacity(Vehicle v) {
        Double used = deliveries.sumWeightForVehicle(v.getId(), DeliveryStatus.ACTIVE);
        return v.getCapacityKg() - (used != null ? used : 0.0);
    }
}
