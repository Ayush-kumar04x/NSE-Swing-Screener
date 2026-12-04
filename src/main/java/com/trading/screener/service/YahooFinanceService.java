package com.trading.screener.service;

import com.trading.screener.model.StockCandle;
import com.trading.screener.repository.StockCandleRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class YahooFinanceService {

    private final StockCandleRepository candleRepository;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public YahooFinanceService(StockCandleRepository candleRepository) {
        this.candleRepository = candleRepository;
    }

    public int syncDailyCandles(String rawSymbol, String range) throws Exception {
        String symbol = rawSymbol.trim().toUpperCase();
        if (!symbol.contains(".")) {
            symbol = symbol + ".NS";
        }

        String safeRange = (range == null || range.isBlank()) ? "1y" : range.trim();
        String url = "https://query1.finance.yahoo.com/v8/finance/chart/" + symbol
                + "?range=" + safeRange + "&interval=1d";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "Mozilla/5.0")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Yahoo Finance returned HTTP " + response.statusCode() + " for " + symbol);
        }

        String json = response.body();
        List<Long> timestamps = extractLongArray(json, "timestamp");
        List<Double> opens = extractDoubleArray(json, "open");
        List<Double> highs = extractDoubleArray(json, "high");
        List<Double> lows = extractDoubleArray(json, "low");
        List<Double> closes = extractDoubleArray(json, "close");
        List<Long> volumes = extractLongArray(json, "volume");

        if (timestamps.isEmpty() || closes.isEmpty()) {
            throw new RuntimeException("No chart data returned for " + symbol);
        }

        List<StockCandle> toSave = new ArrayList<>();
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        int count = Math.min(timestamps.size(), closes.size());

        for (int i = 0; i < count; i++) {
            Double closeVal = closes.get(i);
            if (closeVal == null) continue;

            LocalDate tradeDate = Instant.ofEpochSecond(timestamps.get(i))
                    .atZone(ist)
                    .toLocalDate();

            if (candleRepository.existsBySymbolAndTradeDate(symbol, tradeDate)) continue;

            double openVal = (i < opens.size() && opens.get(i) != null) ? opens.get(i) : closeVal;
            double highVal = (i < highs.size() && highs.get(i) != null) ? highs.get(i) : closeVal;
            double lowVal = (i < lows.size() && lows.get(i) != null) ? lows.get(i) : closeVal;
            long volVal = (i < volumes.size() && volumes.get(i) != null) ? volumes.get(i) : 0L;

            StockCandle candle = new StockCandle();
            candle.setSymbol(symbol);
            candle.setTradeDate(tradeDate);
            candle.setOpenPrice(BigDecimal.valueOf(openVal).setScale(2, RoundingMode.HALF_UP));
            candle.setHighPrice(BigDecimal.valueOf(highVal).setScale(2, RoundingMode.HALF_UP));
            candle.setLowPrice(BigDecimal.valueOf(lowVal).setScale(2, RoundingMode.HALF_UP));
            candle.setClosePrice(BigDecimal.valueOf(closeVal).setScale(2, RoundingMode.HALF_UP));
            candle.setVolume(volVal);
            toSave.add(candle);
        }

        candleRepository.saveAll(toSave);
        return toSave.size();
    }

    private List<Double> extractDoubleArray(String json, String key) {
        List<Double> result = new ArrayList<>();
        String raw = extractArrayContent(json, key);
        if (raw == null) return result;

        for (String token : raw.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty() || "null".equals(trimmed)) {
                result.add(null);
            } else {
                result.add(Double.parseDouble(trimmed));
            }
        }
        return result;
    }

    private List<Long> extractLongArray(String json, String key) {
        List<Long> result = new ArrayList<>();
        String raw = extractArrayContent(json, key);
        if (raw == null) return result;

        for (String token : raw.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty() || "null".equals(trimmed)) {
                result.add(null);
            } else {
                result.add(Long.parseLong(trimmed));
            }
        }
        return result;
    }

    private String extractArrayContent(String json, String key) {
        Pattern pattern = Pattern.compile("\"" + key + "\"\\s*:\\s*\\[(.*?)\\]");
        Matcher matcher = pattern.matcher(json);
        return matcher.find() ? matcher.group(1) : null;
    }
    public java.util.Map<String, Object> syncBatchDailyCandles(List<String> symbols, String range) {
        java.util.Map<String, Integer> synced = new java.util.LinkedHashMap<>();
        java.util.Map<String, String> failed = new java.util.LinkedHashMap<>();

        for (String raw : symbols) {
            if (raw == null || raw.isBlank()) continue;
            String normalized = raw.trim().toUpperCase();
            if (!normalized.contains(".")) {
                normalized = normalized + ".NS";
            }
            try {
                int count = syncDailyCandles(normalized, range);
                synced.put(normalized, count);
                Thread.sleep(250);
            } catch (Exception e) {
                failed.put(normalized, e.getMessage());
            }
        }

        java.util.Map<String, Object> summary = new java.util.LinkedHashMap<>();
        summary.put("range", (range == null || range.isBlank()) ? "1y" : range.trim());
        summary.put("totalRequested", symbols.size());
        summary.put("synced", synced);
        summary.put("failed", failed);
        return summary;
    }
}