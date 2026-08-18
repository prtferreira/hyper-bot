# Hyperliquid Market Grid

Dashboard Java/Spring Boot com quatro gráficos candlestick da API pública Hyperliquid: HYPE, BTC, SOL e o perp HIP-3 `xyz:XYZ100` (NASDAQ/XYZ100).

## Executar

Requer Java 17+ e Maven 3.9+.

```powershell
mvn spring-boot:run
```

Abrir `http://localhost:8081` no Chrome. Os preços e a vela atual são atualizados a cada segundo;
o histórico de candles é sincronizado a cada minuto. Não requer API key nem wallet.

## API local

`GET /api/dashboard?interval=15m&limit=220`

Intervalos disponíveis: `1m`, `3m`, `5m`, `15m`, `30m`, `1h`, `2h`, `4h`, `8h`, `12h`, `1d`, `3d`, `1w`.
