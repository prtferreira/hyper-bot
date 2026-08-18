package pt.hyperliquid.dashboard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.springframework.http.HttpStatus.BAD_GATEWAY;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
public class HyperliquidService {
    private static final Map<String, String> MARKETS = Map.of(
            "HYPE", "HYPE", "BTC", "BTC", "SOL", "SOL", "XYZ100", "xyz:XYZ100");
    private static final Map<String, Long> INTERVAL_MS = Map.ofEntries(
            Map.entry("1m", 60_000L), Map.entry("3m", 180_000L), Map.entry("5m", 300_000L),
            Map.entry("15m", 900_000L), Map.entry("30m", 1_800_000L), Map.entry("1h", 3_600_000L),
            Map.entry("2h", 7_200_000L), Map.entry("4h", 14_400_000L), Map.entry("8h", 28_800_000L),
            Map.entry("12h", 43_200_000L), Map.entry("1d", 86_400_000L), Map.entry("3d", 259_200_000L),
            Map.entry("1w", 604_800_000L));

    private final RestClient client;
    private final ObjectMapper mapper;

    public HyperliquidService(RestClient.Builder builder, ObjectMapper mapper,
                              @Value("${hyperliquid.api-url:https://api.hyperliquid.xyz/info}") String apiUrl) {
        this.client = builder.baseUrl(apiUrl).build();
        this.mapper = mapper;
    }

    public Map<String, List<Candle>> dashboard(String interval, int limit) {
        if (!INTERVAL_MS.containsKey(interval)) {
            throw new ResponseStatusException(BAD_REQUEST, "Intervalo inválido: " + interval);
        }
        long end = System.currentTimeMillis();
        long start = end - INTERVAL_MS.get(interval) * (limit + 2L);
        Map<String, CompletableFuture<List<Candle>>> jobs = new LinkedHashMap<>();
        MARKETS.forEach((label, coin) -> jobs.put(label,
                CompletableFuture.supplyAsync(() -> candles(coin, interval, start, end))));
        CompletableFuture.allOf(jobs.values().toArray(CompletableFuture[]::new)).join();
        Map<String, List<Candle>> result = new LinkedHashMap<>();
        jobs.forEach((key, job) -> result.put(key, job.join().stream().skip(Math.max(0, job.join().size() - limit)).toList()));
        return result;
    }

    public Map<String, Double> prices() {
        CompletableFuture<JsonNode> main = CompletableFuture.supplyAsync(() -> allMids(null));
        CompletableFuture<JsonNode> xyz = CompletableFuture.supplyAsync(() -> allMids("xyz"));
        CompletableFuture.allOf(main, xyz).join();
        return Map.of(
                "HYPE", price(main.join(), "HYPE"),
                "BTC", price(main.join(), "BTC"),
                "SOL", price(main.join(), "SOL"),
                "XYZ100", price(xyz.join(), "xyz:XYZ100"));
    }

    private JsonNode allMids(String dex) {
        try {
            Map<String, String> body = dex == null
                    ? Map.of("type", "allMids")
                    : Map.of("type", "allMids", "dex", dex);
            String json = client.post().contentType(MediaType.APPLICATION_JSON).body(body)
                    .retrieve().body(String.class);
            return mapper.readTree(json);
        } catch (Exception exception) {
            throw new ResponseStatusException(BAD_GATEWAY, "Falha ao obter preços da Hyperliquid", exception);
        }
    }

    private double price(JsonNode mids, String coin) {
        JsonNode value = mids.get(coin);
        if (value == null) throw new ResponseStatusException(BAD_GATEWAY, "Preço indisponível para " + coin);
        return value.asDouble();
    }

    private List<Candle> candles(String coin, String interval, long start, long end) {
        try {
            Map<String, Object> req = Map.of("coin", coin, "interval", interval, "startTime", start, "endTime", end);
            String json = client.post().contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("type", "candleSnapshot", "req", req))
                    .retrieve().body(String.class);
            JsonNode root = mapper.readTree(json);
            if (!root.isArray()) throw new IllegalStateException("Resposta inesperada para " + coin);
            List<RawCandle> rawCandles = mapper.convertValue(root,
                    mapper.getTypeFactory().constructCollectionType(List.class, RawCandle.class));
            return rawCandles.stream().map(RawCandle::toCandle).toList();
        } catch (Exception exception) {
            throw new ResponseStatusException(BAD_GATEWAY, "Falha ao obter " + coin + " da Hyperliquid", exception);
        }
    }

    private record RawCandle(long t, String o, String h, String l, String c, String v) {
        Candle toCandle() {
            return new Candle(t, Double.parseDouble(o), Double.parseDouble(h), Double.parseDouble(l),
                    Double.parseDouble(c), Double.parseDouble(v));
        }
    }
}
