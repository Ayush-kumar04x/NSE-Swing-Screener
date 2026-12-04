package com.trading.screener.service;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class IndicatorService {

    public double calculateSMA(List<Double> closes, int period) {
        if (closes.size() < period) {
            throw new IllegalArgumentException("Not enough data for SMA");
        }
        double sum = 0.0;
        int start = closes.size() - period;
        for (int i = start; i < closes.size(); i++) {
            sum += closes.get(i);
        }
        return sum / period;
    }

    public double calculateEMA(List<Double> closes, int period) {
        if (closes.size() < period) {
            throw new IllegalArgumentException("Not enough data for EMA");
        }
        double multiplier = 2.0 / (period + 1);
        double ema = calculateSMA(closes.subList(0, period), period);

        for (int i = period; i < closes.size(); i++) {
            ema = ((closes.get(i) - ema) * multiplier) + ema;
        }
        return ema;
    }

    public double calculateRSI(List<Double> closes, int period) {
        if (closes.size() <= period) {
            throw new IllegalArgumentException("Not enough data for RSI");
        }
        double gainSum = 0.0;
        double lossSum = 0.0;

        for (int i = 1; i <= period; i++) {
            double diff = closes.get(i) - closes.get(i - 1);
            if (diff >= 0) gainSum += diff;
            else lossSum -= diff;
        }

        double avgGain = gainSum / period;
        double avgLoss = lossSum / period;

        for (int i = period + 1; i < closes.size(); i++) {
            double diff = closes.get(i) - closes.get(i - 1);
            double currentGain = diff > 0 ? diff : 0;
            double currentLoss = diff < 0 ? -diff : 0;

            avgGain = ((avgGain * (period - 1)) + currentGain) / period;
            avgLoss = ((avgLoss * (period - 1)) + currentLoss) / period;
        }

        if (avgLoss == 0) return 100.0;
        double rs = avgGain / avgLoss;
        return 100.0 - (100.0 / (1.0 + rs));
    }
}