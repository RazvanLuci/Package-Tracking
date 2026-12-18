package ro.scd.packagetracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ro.scd.packagetracking.dto.NotificationDto;
import ro.scd.packagetracking.dto.ParcelEventMessage;
import ro.scd.packagetracking.exception.NotFoundException;
import ro.scd.packagetracking.model.Customer;
import ro.scd.packagetracking.model.Notification;
import ro.scd.packagetracking.model.NotificationType;
import ro.scd.packagetracking.model.Parcel;
import ro.scd.packagetracking.repository.CustomerRepository;
import ro.scd.packagetracking.repository.NotificationRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stores notifications for the sender and the recipient of a parcel and pushes them to all
 * connected WebSocket clients (this is the "active server" mechanism of the project).
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final CustomerRepository customers;
    private final SimpMessagingTemplate messaging;
    private final ParcelMapper mapper;

    @Transactional
    public void notifyParties(Parcel parcel, NotificationType type, String message) {
        Map<Long, Customer> parties = new LinkedHashMap<>();
        parties.put(parcel.getSender().getId(), parcel.getSender());
        parties.put(parcel.getRecipient().getId(), parcel.getRecipient());

        LocalDateTime now = LocalDateTime.now();
        List<NotificationDto> created = new ArrayList<>();
        for (Customer customer : parties.values()) {
            Notification n = new Notification();
            n.setCustomer(customer);
            n.setParcel(parcel);
            n.setType(type);
            n.setMessage(message);
            n.setCreatedAt(now);
            n.setSeen(false);
            notifications.save(n);
            created.add(mapper.toDto(n));
        }

        ParcelEventMessage feed = new ParcelEventMessage(
                parcel.getId(), parcel.getTrackingNumber(), parcel.getStatus(), type, message, now);

        runAfterCommit(() -> {
            for (NotificationDto dto : created) {
                messaging.convertAndSend("/topic/customers/" + dto.customerId(), dto);
            }
            messaging.convertAndSend("/topic/parcels", feed);
        });
    }

    @Transactional(readOnly = true)
    public boolean hasAlert(Long parcelId, NotificationType type) {
        return notifications.existsByParcelIdAndType(parcelId, type);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> latest() {
        return notifications.findTop50ByOrderByCreatedAtDescIdDesc().stream().map(mapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> forCustomer(Long customerId) {
        if (!customers.existsById(customerId)) {
            throw new NotFoundException("Clientul " + customerId + " nu există");
        }
        return notifications.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId).stream()
                .map(mapper::toDto).toList();
    }

    @Transactional
    public NotificationDto markSeen(Long id) {
        Notification n = notifications.findById(id)
                .orElseThrow(() -> new NotFoundException("Notificarea " + id + " nu există"));
        n.setSeen(true);
        return mapper.toDto(n);
    }

    @Transactional
    public int markAllSeen(Long customerId) {
        List<Notification> list = notifications.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId);
        int changed = 0;
        for (Notification n : list) {
            if (!n.isSeen()) {
                n.setSeen(true);
                changed++;
            }
        }
        return changed;
    }

    private void runAfterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }
}
