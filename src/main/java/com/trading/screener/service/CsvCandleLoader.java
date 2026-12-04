package com.trading.screener.service;

import com.trading.screener.model.StockCandle;
import com.trading.screener.repository.StockCandleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@Component
public class CsvCandleLoader implements CommandLineRunner {

    private final StockCandleRepository candleRepository;

    public CsvCandleLoader(StockCandleRepository candleRepository) {
        this.candleRepository = candleRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        ClassPathResource resource = new ClassPathResource("sample_candles.csv");
        if (!resource.exists()) return;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            boolean isHeader = true;
            while ((line = reader.readLine()) != null) {
                if (isHeader) {
                    isHeader = false;
                    continue;
                }
                if (line.isBlank()) continue;

                String[] cols = line.split(",");
                String symbol = cols[0].trim();
                LocalDate date = LocalDate.parse(cols[1].trim());
                BigDecimal open = new BigDecimal(cols[2].trim());
                BigDecimal high = new BigDecimal(cols[3].trim());
                BigDecimal low = new BigDecimal(cols[4].trim());
                BigDecimal close = new BigDecimal(cols[5].trim());
                long volume = Long.parseLong(cols[6].trim());

                if (!candleRepository.existsBySymbolAndTradeDate(symbol, date)) {
                    candleRepository.save(new StockCandle(symbol, date, open, high, low, close, volume));
                }
            }
        }
    }
}