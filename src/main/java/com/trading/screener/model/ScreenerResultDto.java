package com.trading.screener.model;

import java.time.LocalDate;
import java.util.List;

public class ScreenerResultDto {

    private String symbol;
    private LocalDate latestDate;
    private double closePrice;

    // 1D Indicators
    private double ema10_1D;
    private double ema20_1D;
    private double ema50_1D;
    private double ema200_1D;
    private double rsi14_1D;
    private double volumeRatio20D;

    // 1W Indicators
    private double ema10_1W;
    private double ema20_1W;

    // Swing Strategy Signals
    private boolean bullishEmaStack;
    private boolean pullbackToEma;
    private boolean freshEmaCrossover;
    private List<String> matchedSetups;

    public ScreenerResultDto() {
    }

    public ScreenerResultDto(String symbol,
                             LocalDate latestDate,
                             double closePrice,
                             double ema10_1D,
                             double ema20_1D,
                             double ema50_1D,
                             double ema200_1D,
                             double rsi14_1D,
                             double volumeRatio20D,
                             double ema10_1W,
                             double ema20_1W,
                             boolean bullishEmaStack,
                             boolean pullbackToEma,
                             boolean freshEmaCrossover,
                             List<String> matchedSetups) {
        this.symbol = symbol;
        this.latestDate = latestDate;
        this.closePrice = closePrice;
        this.ema10_1D = ema10_1D;
        this.ema20_1D = ema20_1D;
        this.ema50_1D = ema50_1D;
        this.ema200_1D = ema200_1D;
        this.rsi14_1D = rsi14_1D;
        this.volumeRatio20D = volumeRatio20D;
        this.ema10_1W = ema10_1W;
        this.ema20_1W = ema20_1W;
        this.bullishEmaStack = bullishEmaStack;
        this.pullbackToEma = pullbackToEma;
        this.freshEmaCrossover = freshEmaCrossover;
        this.matchedSetups = matchedSetups;
    }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public LocalDate getLatestDate() { return latestDate; }
    public void setLatestDate(LocalDate latestDate) { this.latestDate = latestDate; }

    public double getClosePrice() { return closePrice; }
    public void setClosePrice(double closePrice) { this.closePrice = closePrice; }

    public double getEma10_1D() { return ema10_1D; }
    public void setEma10_1D(double ema10_1D) { this.ema10_1D = ema10_1D; }

    public double getEma20_1D() { return ema20_1D; }
    public void setEma20_1D(double ema20_1D) { this.ema20_1D = ema20_1D; }

    public double getEma50_1D() { return ema50_1D; }
    public void setEma50_1D(double ema50_1D) { this.ema50_1D = ema50_1D; }

    public double getEma200_1D() { return ema200_1D; }
    public void setEma200_1D(double ema200_1D) { this.ema200_1D = ema200_1D; }

    public double getRsi14_1D() { return rsi14_1D; }
    public void setRsi14_1D(double rsi14_1D) { this.rsi14_1D = rsi14_1D; }

    public double getVolumeRatio20D() { return volumeRatio20D; }
    public void setVolumeRatio20D(double volumeRatio20D) { this.volumeRatio20D = volumeRatio20D; }

    public double getEma10_1W() { return ema10_1W; }
    public void setEma10_1W(double ema10_1W) { this.ema10_1W = ema10_1W; }

    public double getEma20_1W() { return ema20_1W; }
    public void setEma20_1W(double ema20_1W) { this.ema20_1W = ema20_1W; }

    public boolean isBullishEmaStack() { return bullishEmaStack; }
    public void setBullishEmaStack(boolean bullishEmaStack) { this.bullishEmaStack = bullishEmaStack; }

    public boolean isPullbackToEma() { return pullbackToEma; }
    public void setPullbackToEma(boolean pullbackToEma) { this.pullbackToEma = pullbackToEma; }

    public boolean isFreshEmaCrossover() { return freshEmaCrossover; }
    public void setFreshEmaCrossover(boolean freshEmaCrossover) { this.freshEmaCrossover = freshEmaCrossover; }

    public List<String> getMatchedSetups() { return matchedSetups; }
    public void setMatchedSetups(List<String> matchedSetups) { this.matchedSetups = matchedSetups; }
}