package com.trading.screener.service;

import com.trading.screener.model.ScreenerResultDto;
import com.trading.screener.model.StockCandle;
import com.trading.screener.repository.StockCandleRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ScreenerService {

    private final IndicatorService indicatorService;
    private final StockCandleRepository candleRepository;

    public ScreenerService(IndicatorService indicatorService, StockCandleRepository candleRepository) {
        this.indicatorService = indicatorService;
        this.candleRepository = candleRepository;
    }

    public List<ScreenerResultDto> runCustomScreen(double minRsi,
                                                   double maxRsi,
                                                   boolean above10Ema1D,
                                                   boolean above20Ema1D,
                                                   boolean above50Ema,
                                                   boolean above200Ema,
                                                   boolean above10Ema1W,
                                                   boolean above20Ema1W,
                                                   boolean volumeBreakout,
                                                   boolean bullishStackOnly,
                                                   boolean pullbackOnly,
                                                   boolean freshCrossoverOnly,
                                                   boolean anySetupOnly) {
        List<ScreenerResultDto> matchedStocks = new ArrayList<>();
        List<String> allSymbols = candleRepository.findAllDistinctSymbols();

        for (String symbol : allSymbols) {
            List<StockCandle> candles = candleRepository.findCandlesBySymbolOrderByDateAsc(symbol);
            if (candles.size() < 201) continue;

            List<Double> dailyCloses = candles.stream()
                    .map(c -> c.getClosePrice().doubleValue())
                    .toList();

            List<Double> prevDailyCloses = dailyCloses.subList(0, dailyCloses.size() - 1);

            List<Double> weeklyCloses = buildWeeklyCloses(candles);
            if (weeklyCloses.size() < 20) continue;

            StockCandle latestCandle = candles.get(candles.size() - 1);
            double currentPrice = dailyCloses.get(dailyCloses.size() - 1);

            // Today's 1D indicators
            double ema10_1D = indicatorService.calculateEMA(dailyCloses, 10);
            double ema20_1D = indicatorService.calculateEMA(dailyCloses, 20);
            double ema50_1D = indicatorService.calculateEMA(dailyCloses, 50);
            double ema200_1D = indicatorService.calculateEMA(dailyCloses, 200);
            double rsi14_1D = indicatorService.calculateRSI(dailyCloses, 14);
            double volumeRatio = calculateVolumeRatio(candles, 20);

            // Yesterday's 1D EMAs (for slope & fresh crossover checks)
            double prevEma10_1D = indicatorService.calculateEMA(prevDailyCloses, 10);
            double prevEma20_1D = indicatorService.calculateEMA(prevDailyCloses, 20);

            // 1W indicators
            double ema10_1W = indicatorService.calculateEMA(weeklyCloses, 10);
            double ema20_1W = indicatorService.calculateEMA(weeklyCloses, 20);

            // Strategy 1: Bullish EMA Stack (10 > 20 > 50 > 200 on 1D + above 10W & 20W EMA)
            boolean isBullishStack = (ema10_1D > ema20_1D)
                    && (ema20_1D > ema50_1D)
                    && (ema50_1D > ema200_1D)
                    && (currentPrice > ema10_1W)
                    && (currentPrice > ema20_1W);

            // Strategy 2: Pullback to rising 10D or 20D EMA (within +/-1.5%, above 50D EMA, RSI 45-65)
            boolean rising10Ema = ema10_1D > prevEma10_1D;
            boolean rising20Ema = ema20_1D > prevEma20_1D;
            boolean near10Ema = rising10Ema && isWithinPercent(currentPrice, ema10_1D, 1.5);
            boolean near20Ema = rising20Ema && isWithinPercent(currentPrice, ema20_1D, 1.5);
            boolean isPullback = (near10Ema || near20Ema)
                    && (currentPrice > ema50_1D)
                    && (rsi14_1D >= 45.0 && rsi14_1D <= 65.0);

            // Strategy 3: Fresh 10D/20D Bullish EMA Crossover
            boolean isFreshCrossover = (prevEma10_1D <= prevEma20_1D) && (ema10_1D > ema20_1D);

            List<String> setups = new ArrayList<>();
            if (isBullishStack) setups.add("BULLISH_EMA_STACK");
            if (isPullback) setups.add("PULLBACK_10_20_EMA");
            if (isFreshCrossover) setups.add("FRESH_10_20_CROSSOVER");

            // Base indicator filters
            boolean ema10_1DOk = !above10Ema1D || (currentPrice > ema10_1D);
            boolean ema20_1DOk = !above20Ema1D || (currentPrice > ema20_1D);
            boolean ema50Ok = !above50Ema || (currentPrice > ema50_1D);
            boolean ema200Ok = !above200Ema || (currentPrice > ema200_1D);
            boolean ema10_1WOk = !above10Ema1W || (currentPrice > ema10_1W);
            boolean ema20_1WOk = !above20Ema1W || (currentPrice > ema20_1W);
            boolean rsiOk = (rsi14_1D >= minRsi && rsi14_1D <= maxRsi);
            boolean volumeOk = !volumeBreakout || (volumeRatio >= 1.5);

            // Preset strategy filters
            boolean stackFilterOk = !bullishStackOnly || isBullishStack;
            boolean pullbackFilterOk = !pullbackOnly || isPullback;
            boolean crossoverFilterOk = !freshCrossoverOnly || isFreshCrossover;
            boolean anySetupFilterOk = !anySetupOnly || !setups.isEmpty();

            if (ema10_1DOk && ema20_1DOk && ema50Ok && ema200Ok
                    && ema10_1WOk && ema20_1WOk && rsiOk && volumeOk
                    && stackFilterOk && pullbackFilterOk && crossoverFilterOk && anySetupFilterOk) {
                matchedStocks.add(new ScreenerResultDto(
                        symbol,
                        latestCandle.getTradeDate(),
                        round2(currentPrice),
                        round2(ema10_1D),
                        round2(ema20_1D),
                        round2(ema50_1D),
                        round2(ema200_1D),
                        round2(rsi14_1D),
                        round2(volumeRatio),
                        round2(ema10_1W),
                        round2(ema20_1W),
                        isBullishStack,
                        isPullback,
                        isFreshCrossover,
                        setups
                ));
            }
        }

        // Rank by number of matched setups first, then strongest 20D volume ratio
        matchedStocks.sort(Comparator
                .comparingInt((ScreenerResultDto dto) -> dto.getMatchedSetups().size()).reversed()
                .thenComparing(Comparator.comparingDouble(ScreenerResultDto::getVolumeRatio20D).reversed()));

        return matchedStocks;
    }

    private boolean isWithinPercent(double price, double target, double tolerancePercent) {
        if (target <= 0) return false;
        double diffPct = Math.abs(price - target) / target * 100.0;
        return diffPct <= tolerancePercent;
    }

    private List<Double> buildWeeklyCloses(List<StockCandle> sortedDailyCandles) {
        Map<String, Double> weeklyMap = new LinkedHashMap<>();
        WeekFields wf = WeekFields.ISO;

        for (StockCandle c : sortedDailyCandles) {
            LocalDate date = c.getTradeDate();
            int weekYear = date.get(wf.weekBasedYear());
            int weekNum = date.get(wf.weekOfWeekBasedYear());
            String weekKey = weekYear + "-W" + weekNum;
            weeklyMap.put(weekKey, c.getClosePrice().doubleValue());
        }

        return new ArrayList<>(weeklyMap.values());
    }

    private double calculateVolumeRatio(List<StockCandle> candles, int lookback) {
        if (candles.size() <= lookback) return 0.0;
        StockCandle latest = candles.get(candles.size() - 1);
        if (latest.getVolume() == null) return 0.0;

        long sumPrevVolume = 0;
        int start = candles.size() - 1 - lookback;
        int end = candles.size() - 1;
        for (int i = start; i < end; i++) {
            Long vol = candles.get(i).getVolume();
            sumPrevVolume += (vol != null ? vol : 0L);
        }

        double avgVolume = (double) sumPrevVolume / lookback;
        return avgVolume > 0 ? (latest.getVolume() / avgVolume) : 0.0;
    }

    private double round2(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0;
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}