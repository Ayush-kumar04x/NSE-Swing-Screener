package com.trading.screener.repository;

import com.trading.screener.model.StockCandle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface StockCandleRepository extends JpaRepository<StockCandle, Long> {

    boolean existsBySymbolAndTradeDate(String symbol, LocalDate tradeDate);

    @Query("SELECT c.closePrice FROM StockCandle c WHERE c.symbol = :symbol ORDER BY c.tradeDate ASC")
    List<BigDecimal> findClosePricesBySymbolOrderByDateAsc(@Param("symbol") String symbol);

    @Query("SELECT c FROM StockCandle c WHERE c.symbol = :symbol ORDER BY c.tradeDate ASC")
    List<StockCandle> findCandlesBySymbolOrderByDateAsc(@Param("symbol") String symbol);

    @Query("SELECT c.closePrice FROM StockCandle c WHERE c.symbol = :symbol ORDER BY c.tradeDate DESC LIMIT 1")
    BigDecimal findLatestClosePrice(@Param("symbol") String symbol);

    @Query("SELECT DISTINCT c.symbol FROM StockCandle c")
    List<String> findAllDistinctSymbols();
}