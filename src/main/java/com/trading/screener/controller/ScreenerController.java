package com.trading.screener.controller;

import com.trading.screener.model.Alert;
import com.trading.screener.model.ScreenerResultDto;
import com.trading.screener.model.WatchlistItem;
import com.trading.screener.repository.AlertRepository;
import com.trading.screener.repository.StockCandleRepository;
import com.trading.screener.repository.WatchlistRepository;
import com.trading.screener.service.ScreenerService;
import com.trading.screener.service.YahooFinanceService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ScreenerController {

    private final ScreenerService screenerService;
    private final WatchlistRepository watchlistRepository;
    private final AlertRepository alertRepository;
    private final YahooFinanceService yahooFinanceService;
    private final StockCandleRepository candleRepository;

    public ScreenerController(ScreenerService screenerService,
                              WatchlistRepository watchlistRepository,
                              AlertRepository alertRepository,
                              YahooFinanceService yahooFinanceService,
                              StockCandleRepository candleRepository) {
        this.screenerService = screenerService;
        this.watchlistRepository = watchlistRepository;
        this.alertRepository = alertRepository;
        this.yahooFinanceService = yahooFinanceService;
        this.candleRepository = candleRepository;
    }

    // 1. Rich Multi-Timeframe Screener + Swing Strategy Filters
    @GetMapping("/screener")
    public ResponseEntity<?> screenStocks(
            @RequestParam(defaultValue = "0") double minRsi,
            @RequestParam(defaultValue = "100") double maxRsi,
            @RequestParam(defaultValue = "false") boolean above10Ema1D,
            @RequestParam(defaultValue = "false") boolean above20Ema1D,
            @RequestParam(defaultValue = "false") boolean above50Ema,
            @RequestParam(defaultValue = "false") boolean above200Ema,
            @RequestParam(defaultValue = "false") boolean above10Ema1W,
            @RequestParam(defaultValue = "false") boolean above20Ema1W,
            @RequestParam(defaultValue = "false") boolean volumeBreakout,
            @RequestParam(defaultValue = "false") boolean bullishStack,
            @RequestParam(defaultValue = "false") boolean pullback10_20,
            @RequestParam(defaultValue = "false") boolean freshCrossover,
            @RequestParam(defaultValue = "false") boolean anySetup) {

        List<ScreenerResultDto> matches = screenerService.runCustomScreen(
                minRsi, maxRsi,
                above10Ema1D, above20Ema1D,
                above50Ema, above200Ema,
                above10Ema1W, above20Ema1W,
                volumeBreakout,
                bullishStack, pullback10_20, freshCrossover, anySetup);
        return ResponseEntity.ok(matches);
    }

    // 2. One-click Preset Swing Setups
    @GetMapping("/screener/preset/{presetName}")
    public ResponseEntity<?> runPresetScreen(@PathVariable String presetName) {
        String key = presetName.trim().toLowerCase();
        boolean bullishStack = "bullish-stack".equals(key);
        boolean pullback = "pullback".equals(key);
        boolean crossover = "crossover".equals(key);
        boolean anySetup = "any-setup".equals(key);

        if (!bullishStack && !pullback && !crossover && !anySetup) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Unknown preset: " + presetName,
                    "validPresets", List.of("bullish-stack", "pullback", "crossover", "any-setup")
            ));
        }

        List<ScreenerResultDto> matches = screenerService.runCustomScreen(
                0, 100,
                false, false, false, false, false, false, false,
                bullishStack, pullback, crossover, anySetup);
        return ResponseEntity.ok(matches);
    }

    // 3. Single-stock sync from Yahoo Finance
    @PostMapping("/candles/sync")
    public ResponseEntity<?> syncCandles(
            @RequestParam String symbol,
            @RequestParam(defaultValue = "1y") String range) {
        try {
            int inserted = yahooFinanceService.syncDailyCandles(symbol, range);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("symbol", symbol.trim().toUpperCase());
            body.put("range", range);
            body.put("insertedRows", inserted);
            return ResponseEntity.ok(body);
        } catch (Exception e) {
            Map<String, Object> errorBody = new LinkedHashMap<>();
            errorBody.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(errorBody);
        }
    }

    // 4. Batch-sync multiple NSE stocks in one call
    @PostMapping("/candles/sync-batch")
    public ResponseEntity<?> syncBatchCandles(
            @RequestBody List<String> symbols,
            @RequestParam(defaultValue = "1y") String range) {
        if (symbols == null || symbols.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Provide at least one stock symbol."));
        }
        return ResponseEntity.ok(yahooFinanceService.syncBatchDailyCandles(symbols, range));
    }

    // 5. Add or update stock in Watchlist
    @PostMapping("/watchlist")
    public ResponseEntity<?> addToWatchlist(@RequestBody WatchlistItem item) {
        try {
            if (item.getSymbol() == null || item.getSymbol().isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Symbol is required."));
            }

            String normalized = item.getSymbol().trim().toUpperCase();
            if (!normalized.contains(".")) {
                normalized = normalized + ".NS";
            }

            WatchlistItem targetItem = null;
            for (WatchlistItem existing : watchlistRepository.findAll()) {
                if (normalized.equalsIgnoreCase(existing.getSymbol())) {
                    targetItem = existing;
                    break;
                }
            }
            if (targetItem == null) {
                targetItem = new WatchlistItem();
            }

            targetItem.setSymbol(normalized);
            targetItem.setTargetPrice(item.getTargetPrice());
            targetItem.setStopLoss(item.getStopLoss());
            targetItem.setIsActive(true);

            // Populate userId if WatchlistItem has a setUserId method
            try {
                for (var m : WatchlistItem.class.getMethods()) {
                    if ("setUserId".equals(m.getName()) && m.getParameterCount() == 1) {
                        Class<?> paramType = m.getParameterTypes()[0];
                        if (paramType == Long.class || paramType == long.class) {
                            m.invoke(targetItem, 1L);
                        } else if (paramType == Integer.class || paramType == int.class) {
                            m.invoke(targetItem, 1);
                        } else if (paramType == String.class) {
                            m.invoke(targetItem, "1");
                        }
                    }
                }
            } catch (Exception ignored) {
            }

            WatchlistItem saved = watchlistRepository.save(targetItem);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage() != null ? e.getMessage() : "Database save error"));
        }
    }
    // 6. Basic Watchlist list
    @GetMapping("/watchlist")
    public ResponseEntity<List<WatchlistItem>> getWatchlist() {
        return ResponseEntity.ok(watchlistRepository.findAll());
    }

    // 7. Tracked Watchlist with live latest close price & % distance to Target
    @GetMapping("/watchlist/tracked")
    @SuppressWarnings({"rawtypes", "unchecked"})
    public ResponseEntity<?> getTrackedWatchlist() {
        List<WatchlistItem> items = watchlistRepository.findAll();
        List tracked = new ArrayList();

        for (WatchlistItem item : items) {
            BigDecimal latestClose = candleRepository.findLatestClosePrice(item.getSymbol());
            double current = latestClose != null ? latestClose.doubleValue() : 0.0;
            double target = item.getTargetPrice() != null ? item.getTargetPrice().doubleValue() : 0.0;
            double sl = item.getStopLoss() != null ? item.getStopLoss().doubleValue() : 0.0;

            double toTargetPct = (current > 0 && target > 0) ? ((target - current) / current) * 100.0 : 0.0;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", item.getId());
            row.put("symbol", item.getSymbol());
            row.put("currentPrice", Math.round(current * 100.0) / 100.0);
            row.put("targetPrice", target);
            row.put("stopLoss", sl);
            row.put("toTargetPct", Math.round(toTargetPct * 100.0) / 100.0);
            row.put("isActive", item.getIsActive());
            tracked.add(row);
        }
        return ResponseEntity.ok(tracked);
    }
    // 8. Refresh latest Yahoo Finance prices for Watchlist symbols
    @PostMapping("/watchlist/refresh")
    public ResponseEntity<?> refreshWatchlistPrices() {
        List<String> activeSymbols = watchlistRepository.findAll().stream()
                .filter(w -> Boolean.TRUE.equals(w.getIsActive()))
                .map(WatchlistItem::getSymbol)
                .distinct()
                .toList();

        if (activeSymbols.isEmpty()) {
            return ResponseEntity.ok(Map.of("message", "No active watchlist symbols to refresh."));
        }
        return ResponseEntity.ok(yahooFinanceService.syncBatchDailyCandles(activeSymbols, "5d"));
    }

    // 9. Remove stock from Watchlist
    @DeleteMapping("/watchlist/{id}")
    public ResponseEntity<?> deleteWatchlistItem(@PathVariable Long id) {
        if (!watchlistRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        watchlistRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("deletedId", id));
    }

    // 10. View triggered alerts
    @GetMapping("/alerts")
    public ResponseEntity<List<Alert>> getAlerts() {
        return ResponseEntity.ok(alertRepository.findAllByOrderByTriggeredAtDesc());
    }
    // 11. Delete a single triggered alert
    @DeleteMapping("/alerts/{id}")
    @Transactional
    public ResponseEntity<?> deleteAlert(@PathVariable Long id) {
        try {
            if (!alertRepository.existsById(id)) {
                return ResponseEntity.notFound().build();
            }
            alertRepository.deleteById(id);
            return ResponseEntity.ok(Map.of("deletedAlertId", id));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage() != null ? e.getMessage() : "Delete failed"));
        }
    }

    // 12. Clear all triggered alerts
    @DeleteMapping("/alerts")
    @Transactional
    public ResponseEntity<?> clearAllAlerts() {
        try {
            alertRepository.deleteAllInBatch();
            return ResponseEntity.ok(Map.of("message", "All alerts cleared"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage() != null ? e.getMessage() : "Clear failed"));
        }
    }
}