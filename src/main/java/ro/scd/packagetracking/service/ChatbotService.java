package ro.scd.packagetracking.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ro.scd.packagetracking.dto.ChatResponse;
import ro.scd.packagetracking.dto.ParcelResponse;
import ro.scd.packagetracking.dto.StatsSummary;
import ro.scd.packagetracking.dto.TrackingEventDto;
import ro.scd.packagetracking.dto.TrackingView;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI integration. The question is enriched with REAL data from the database (the parcel mentioned by its
 * tracking number, or the overall statistics) and sent to a local Ollama model. If Ollama is not running,
 * a rule-based answer built from the same data is returned, so the feature never breaks the application.
 */
@Slf4j
@Service
public class ChatbotService {

    private static final Pattern TRACKING = Pattern.compile("PT-[A-Z0-9]{8}", Pattern.CASE_INSENSITIVE);

    private final TrackingService trackingService;
    private final StatsService statsService;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    private final String ollamaUrl;
    private final String ollamaModel;

    public ChatbotService(TrackingService trackingService,
                          StatsService statsService,
                          @Value("${app.ollama.url:http://localhost:11434}") String ollamaUrl,
                          @Value("${app.ollama.model:llama3.2:1b}") String ollamaModel) {
        this.trackingService = trackingService;
        this.statsService = statsService;
        this.ollamaUrl = ollamaUrl;
        this.ollamaModel = ollamaModel;
    }

    public ChatResponse ask(String question) {
        String trackingNumber = null;
        String context;
        Matcher m = TRACKING.matcher(question);
        if (m.find()) {
            trackingNumber = m.group().toUpperCase();
            try {
                context = describe(trackingService.track(trackingNumber));
            } catch (RuntimeException ex) {
                context = "Nu există niciun colet cu codul " + trackingNumber + " în baza de date.";
            }
        } else {
            context = describe(statsService.summary());
        }

        String prompt = "Ești asistentul unei firme de curierat. Răspunde scurt, în limba română, "
                + "folosind DOAR datele de mai jos. Dacă informația lipsește, spune că nu o ai.\n\n"
                + "DATE:\n" + context + "\n\nÎNTREBARE: " + question;

        try {
            String answer = callOllama(prompt);
            if (answer != null && !answer.isBlank()) {
                return new ChatResponse(answer.trim(), ollamaModel, true, trackingNumber);
            }
        } catch (Exception ex) {
            log.warn("Ollama unavailable ({}), using rule-based answer", ex.getMessage());
        }
        return new ChatResponse(context, "rule-based", false, trackingNumber);
    }

    private String callOllama(String prompt) throws Exception {
        String body = json.writeValueAsString(Map.of("model", ollamaModel, "prompt", prompt, "stream", false));
        HttpRequest request = HttpRequest.newBuilder(URI.create(ollamaUrl + "/api/generate"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }
        JsonNode node = json.readTree(response.body());
        return node.path("response").asText(null);
    }

    private String describe(TrackingView v) {
        ParcelResponse p = v.parcel();
        StringBuilder sb = new StringBuilder();
        sb.append("Coletul ").append(p.trackingNumber()).append(" (").append(p.description()).append("), ")
                .append(p.weightKg()).append(" kg, status ").append(p.status())
                .append(", progres ").append(v.progress()).append("%.\n");
        sb.append("Expeditor: ").append(p.senderName()).append(", destinatar: ").append(p.recipientName())
                .append(", destinație: ").append(p.destinationCity()).append(".\n");
        sb.append("Livrare estimată: ").append(p.expectedDelivery())
                .append(p.overdue() ? " (ÎNTÂRZIAT)" : "").append(". Plătit: ").append(p.paid() ? "da" : "nu").append(".\n");
        if (v.delivery() != null) {
            sb.append("Curier: ").append(v.delivery().courierName()).append(", vehicul ")
                    .append(v.delivery().vehiclePlate()).append(".\n");
        }
        List<TrackingEventDto> t = v.timeline();
        if (!t.isEmpty()) {
            TrackingEventDto last = t.get(t.size() - 1);
            sb.append("Ultimul eveniment: ").append(last.status()).append(" la ").append(last.occurredAt())
                    .append(last.location() != null ? " (" + last.location() + ")" : "").append(".");
        }
        return sb.toString();
    }

    private String describe(StatsSummary s) {
        return "Statistici: " + s.totalParcels() + " colete în total, " + s.delivered() + " livrate, "
                + s.overdue() + " întârziate. Pe status: " + s.byStatus() + ". Clienți: " + s.customers()
                + ", curieri: " + s.couriers() + ", încasări: " + s.revenue() + " RON"
                + (s.avgDeliveryHours() != null ? ", timp mediu de livrare: " + s.avgDeliveryHours() + " ore." : ".");
    }
}
