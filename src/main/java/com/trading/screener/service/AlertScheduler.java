package com.trading.screener.service;

import com.trading.screener.model.Alert;
import com.trading.screener.model.WatchlistItem;
import com.trading.screener.repository.AlertRepository;
import com.trading.screener.repository.StockCandleRepository;
import com.trading.screener.repository.WatchlistRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class AlertScheduler {

    private final WatchlistRepository watchlistRepo;
    private final AlertRepository alertRepo;
    private final StockCandleRepository candleRepo;

    public AlertScheduler(WatchlistRepository watchlistRepo,
                          AlertRepository alertRepo,
                          StockCandleRepository candleRepo) {
        this.watchlistRepo = watchlistRepo;
        this.alertRepo = alertRepo;
        this.candleRepo = candleRepo;
    }

    @Scheduled(fixedRate = 300000)
    public void checkWatchlistAlerts() {
        List<WatchlistItem> activeItems = watchlistRepo.findByIsActiveTrue();

        for (WatchlistItem item : activeItems) {
            BigDecimal latestPrice = candleRepo.findLatestClosePrice(item.getSymbol());
            if (latestPrice == null) continue;

            if (item.getTargetPrice() != null && latestPrice.compareTo(item.getTargetPrice()) >= 0) {
                createAlert(item, "TARGET_HIT", latestPrice, "Target reached for " + item.getSymbol());
            } else if (item.getStopLoss() != null && latestPrice.compareTo(item.getStopLoss()) <= 0) {
                createAlert(item, "STOPLOSS_HIT", latestPrice, "Stop-loss triggered for " + item.getSymbol());
            }
        }
    }

    private void createAlert(WatchlistItem item, String type, BigDecimal price, String msg) {
        Alert alert = new Alert(item.getId(), item.getSymbol(), type, price, msg);
        alertRepo.save(alert);

        item.setIsActive(false);
        watchlistRepo.save(item);
    }
}