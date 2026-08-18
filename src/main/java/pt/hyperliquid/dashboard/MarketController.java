package pt.hyperliquid.dashboard;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MarketController {
    private final HyperliquidService service;

    public MarketController(HyperliquidService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    public Map<String, List<Candle>> dashboard(
            @RequestParam(defaultValue = "15m") String interval,
            @RequestParam(defaultValue = "160") int limit) {
        return service.dashboard(interval, Math.max(20, Math.min(limit, 500)));
    }

    @GetMapping("/prices")
    public Map<String, Double> prices() {
        return service.prices();
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
