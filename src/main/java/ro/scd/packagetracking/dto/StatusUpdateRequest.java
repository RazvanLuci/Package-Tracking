package ro.scd.packagetracking.dto;

import jakarta.validation.constraints.NotNull;
import ro.scd.packagetracking.model.ParcelStatus;

public record StatusUpdateRequest(@NotNull ParcelStatus status, String location, String note) {
}
