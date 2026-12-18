package ro.scd.packagetracking.dto;

/** aiAvailable = false means Ollama could not be reached and a rule-based answer was returned. */
public record ChatResponse(String answer, String model, boolean aiAvailable, String trackingNumber) {
}
