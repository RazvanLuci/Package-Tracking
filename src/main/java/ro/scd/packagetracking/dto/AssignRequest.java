package ro.scd.packagetracking.dto;

import java.time.LocalDateTime;

/** All fields optional: a missing courier / vehicle is chosen automatically by the server. */
public record AssignRequest(Long courierId, Long vehicleId, LocalDateTime scheduledAt) {
}
