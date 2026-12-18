package ro.scd.packagetracking.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.scd.packagetracking.dto.AssignRequest;
import ro.scd.packagetracking.dto.ParcelRequest;
import ro.scd.packagetracking.dto.ParcelResponse;
import ro.scd.packagetracking.dto.PaymentRequest;
import ro.scd.packagetracking.dto.PaymentResponse;
import ro.scd.packagetracking.dto.StatusUpdateRequest;
import ro.scd.packagetracking.dto.TrackingEventDto;
import ro.scd.packagetracking.dto.TrackingView;
import ro.scd.packagetracking.model.ParcelStatus;
import ro.scd.packagetracking.service.ParcelService;
import ro.scd.packagetracking.service.TrackingService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/packages")
@RequiredArgsConstructor
public class ParcelController {

    private final ParcelService service;
    private final TrackingService trackingService;

    // ---- CRUD
    @GetMapping
    public List<ParcelResponse> all() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public ParcelResponse one(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParcelResponse create(@Valid @RequestBody ParcelRequest body) {
        return service.create(body);
    }

    @PutMapping("/{id}")
    public ParcelResponse update(@PathVariable Long id, @Valid @RequestBody ParcelRequest body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    // ---- complex operations
    /** Multi-criteria filter (custom query). */
    @GetMapping("/search")
    public List<ParcelResponse> search(
            @RequestParam(required = false) ParcelStatus status,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.search(status, city, customerId, from, to);
    }

    /** Late parcels (custom query). */
    @GetMapping("/overdue")
    public List<ParcelResponse> overdue() {
        return service.overdue();
    }

    @GetMapping("/track/{trackingNumber}")
    public TrackingView track(@PathVariable String trackingNumber) {
        return trackingService.track(trackingNumber);
    }

    @GetMapping("/{id}/timeline")
    public List<TrackingEventDto> timeline(@PathVariable Long id) {
        return service.timeline(id);
    }

    @PostMapping("/{id}/assign")
    public ParcelResponse assign(@PathVariable Long id, @RequestBody(required = false) AssignRequest body) {
        return service.assign(id, body);
    }

    @PostMapping("/{id}/status")
    public ParcelResponse status(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest body) {
        return service.updateStatus(id, body);
    }

    @PostMapping("/{id}/pay")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest body) {
        return service.pay(id, body);
    }
}
