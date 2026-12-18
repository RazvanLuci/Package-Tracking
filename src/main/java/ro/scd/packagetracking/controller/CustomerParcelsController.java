package ro.scd.packagetracking.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.scd.packagetracking.dto.NotificationDto;
import ro.scd.packagetracking.dto.ParcelResponse;
import ro.scd.packagetracking.service.NotificationService;
import ro.scd.packagetracking.service.ParcelService;

import java.util.List;
import java.util.Map;

/** Customer-centric views used by the mobile app: my parcels and my notifications. */
@RestController
@RequestMapping("/api/customers/{customerId}")
@RequiredArgsConstructor
public class CustomerParcelsController {

    private final ParcelService parcelService;
    private final NotificationService notificationService;

    @GetMapping("/packages")
    public List<ParcelResponse> parcels(@PathVariable Long customerId) {
        return parcelService.forCustomer(customerId);
    }

    @GetMapping("/notifications")
    public List<NotificationDto> notifications(@PathVariable Long customerId) {
        return notificationService.forCustomer(customerId);
    }

    @PostMapping("/notifications/read-all")
    public Map<String, Integer> readAll(@PathVariable Long customerId) {
        return Map.of("updated", notificationService.markAllSeen(customerId));
    }
}
