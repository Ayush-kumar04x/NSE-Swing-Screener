package com.trading.screener.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "watchlist_id")
    private Long watchlistId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(name = "alert_type", nullable = false, length = 20)
    private String alertType; // TARGET_HIT or STOPLOSS_HIT

    @Column(name = "trigger_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal triggerPrice;

    @Column(length = 255)
    private String message;

    @Column(name = "triggered_at", nullable = false, updatable = false)
    private LocalDateTime triggeredAt = LocalDateTime.now();

    public Alert() {}

    public Alert(Long watchlistId, String symbol, String alertType, BigDecimal triggerPrice, String message) {
        this.watchlistId = watchlistId;
        this.symbol = symbol;
        this.alertType = alertType;
        this.triggerPrice = triggerPrice;
        this.message = message;
    }

    public Long getId() { return id; }
    public Long getWatchlistId() { return watchlistId; }
    public String getSymbol() { return symbol; }
    public String getAlertType() { return alertType; }
    public BigDecimal getTriggerPrice() { return triggerPrice; }
    public String getMessage() { return message; }
    public LocalDateTime getTriggeredAt() { return triggeredAt; }
}