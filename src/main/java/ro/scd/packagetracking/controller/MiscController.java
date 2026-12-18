package ro.scd.packagetracking.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.scd.packagetracking.dto.ChatRequest;
import ro.scd.packagetracking.dto.ChatResponse;
import ro.scd.packagetracking.dto.CourierWorkload;
import ro.scd.packagetracking.dto.DeliveryResponse;
import ro.scd.packagetracking.dto.NotificationDto;
import ro.scd.packagetracking.dto.PaymentResponse;
import ro.scd.packagetracking.dto.StatsSummary;
import ro.scd.packagetracking.model.DeliveryStatus;
import ro.scd.packagetracking.repository.PaymentRepository;
import ro.scd.packagetracking.service.ChatbotService;
import ro.scd.packagetracking.service.DeliveryService;
import ro.scd.packagetracking.service.NotificationService;
import ro.scd.packagetracking.service.ParcelMapper;
import ro.scd.packagetracking.service.StatsService;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Deliveries, payments, notifications, statistics and the AI chatbot. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MiscController {

    private final DeliveryService deliveryService;
    private final NotificationService notificationService;
    private final StatsService statsService;
    private final ChatbotService chatbot;
    private final PaymentRepository payments;
    private final ParcelMapper mapper;

    @GetMapping("/deliveries")
    public List<DeliveryResponse> deliveries(@RequestParam(required = false) DeliveryStatus status,
                                             @RequestParam(required = false) Long courierId) {
        return deliveryService.list(status, courierId);
    }

    @GetMapping("/deliveries/{id}")
    public DeliveryResponse delivery(@PathVariable Long id) {
        return deliveryService.get(id);
    }

    @GetMapping("/couriers/{id}/workload")
    public CourierWorkload workload(@PathVariable Long id) {
        return deliveryService.workload(id);
    }

    @GetMapping("/payments")
    @Transactional(readOnly = true)
    public List<PaymentResponse> payments() {
        return payments.findAllByOrderByPaidAtDesc().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/notifications")
    public List<NotificationDto> notifications() {
        return notificationService.latest();
    }

    @PostMapping("/notifications/{id}/read")
    public NotificationDto read(@PathVariable Long id) {
        return notificationService.markSeen(id);
    }

    @GetMapping("/stats")
    public StatsSummary stats() {
        return statsService.summary();
    }

    @PostMapping("/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest body) {
        return chatbot.ask(body.message());
    }
}
