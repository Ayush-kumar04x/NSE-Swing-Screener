---
title: NSE Swing Screener
emoji: 📈
colorFrom: green
colorTo: blue
sdk: docker
app_port: 7860
pinned: false
---

# NSE Swing Screener

A full-stack **NSE Swing Trading Screener, Watchlist & Price Alert** application built with **Spring Boot**, **Spring Data JPA (MySQL)**, and a lightweight **HTML/CSS/JavaScript** dashboard.

It syncs daily OHLCV market data from Yahoo Finance (auto-appending `.NS` for NSE tickers), computes multi-timeframe technical indicators (**1D & 1W EMAs**, **RSI(14)**, and **20D Volume Ratio**), scans for swing trading setups, and monitors watchlist target/stop-loss alerts on a schedule.

---

## Features

- **Yahoo Finance Market Data Sync**
  - Single-ticker and batch daily candle sync (`/api/candles/sync`, `/api/candles/sync-batch`) with configurable history ranges (`1mo`, `3mo`, `6mo`, `1y`, `2y`, `3y`, `5y`).
  - Automatic `.NS` suffix normalization for NSE symbols (e.g., `RELIANCE` → `RELIANCE.NS`).
  - Seeds initial sample candle data from `sample_candles.csv` on startup (`CsvCandleLoader`).
- **Multi-Timeframe Technical Indicator Engine (`IndicatorService`)**
  - **Daily (1D):** 10 EMA, 20 EMA, 50 EMA, 200 EMA, RSI (14), and 20-day Volume Ratio.
  - **Weekly (1W):** Aggregated ISO-week closes with 10W EMA and 20W EMA.
- **Swing Strategy Presets & Custom Filters (`ScreenerService`)**
  - **Bullish EMA Stack (`bullish-stack`):** `10D EMA > 20D EMA > 50D EMA > 200D EMA` and price above `10W` & `20W` EMAs.
  - **Pullback to 10/20 EMA (`pullback`):** Price within ±1.5% of a rising 10D or 20D EMA, above 50D EMA, with `45 <= RSI(14) <= 65`.
  - **Fresh 10/20 EMA Crossover (`crossover`):** `10D EMA` crossing above `20D EMA` on the latest candle.
  - **Custom Screener:** Filter by RSI range, EMA alignment (1D & 1W), volume breakout (`>= 1.5x` 20D average), or any combined swing setup.
  - Results ranked by number of matched setups and 20D volume ratio.
- **Watchlist & Scheduled Alerts (`AlertScheduler`)**
  - Add/update/delete stocks with `targetPrice` and `stopLoss`.
  - Live tracked watchlist view showing latest close price and percentage distance to target.
  - Background scheduler (`@Scheduled(fixedRate = 300000)`) checks active watchlist items every 5 minutes and triggers `TARGET_HIT` / `STOPLOSS_HIT` alerts.
- **Web Dashboard (`src/main/resources/static/`)**
  - Interactive UI for batch ticker sync, one-click strategy presets, custom technical filters, tracked watchlist management, and alert history.

---

## Tech Stack

- **Backend:** Java 21, Spring Boot 4, Spring Web MVC, Spring Data JPA, Hibernate
- **Database:** MySQL 8
- **Frontend:** Vanilla HTML5, CSS3, JavaScript (`index.html`, `styles.css`, `app.js`)
- **Build Tool:** Maven (`mvnw` / `mvnw.cmd`)

---

## Project Structure

```text
screener/
├── pom.xml
├── mvnw / mvnw.cmd
└── src/
    ├── main/
    │   ├── java/com/trading/screener/
    │   │   ├── ScreenerApplication.java
    │   │   ├── controller/ScreenerController.java
    │   │   ├── model/
    │   │   │   ├── Alert.java
    │   │   │   ├── ScreenerResultDto.java
    │   │   │   ├── StockCandle.java
    │   │   │   └── WatchlistItem.java
    │   │   ├── repository/
    │   │   │   ├── AlertRepository.java
    │   │   │   ├── StockCandleRepository.java
    │   │   │   └── WatchlistRepository.java
    │   │   └── service/
    │   │       ├── AlertScheduler.java
    │   │       ├── CsvCandleLoader.java
    │   │       ├── IndicatorService.java
    │   │       ├── ScreenerService.java
    │   │       └── YahooFinanceService.java
    │   └── resources/
    │       ├── application.properties
    │       ├── sample_candles.csv
    │       └── static/
    │           ├── index.html
    │           ├── app.js
    │           └── styles.css
    └── test/java/com/trading/screener/
        └── ScreenerApplicationTests.java
```

---

## Prerequisites

- **Java 21+**
- **MySQL 8+** running locally on port `3306`
- **Maven** (or use the included `./mvnw` / `mvnw.cmd` wrapper)

---

## Setup & Running Locally

1. **Clone the repository**
   ```bash
   git clone https://github.com/Ayush-kumar04x/NSE-Swing-Screener.git
   cd NSE-Swing-Screener
   ```

2. **Configure MySQL credentials**

   Update `src/main/resources/application.properties` or pass environment variables:
   ```bash
   # Windows PowerShell
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="your_mysql_password"
   ```
   The database `swing_screener` will be created automatically if it does not exist (`createDatabaseIfNotExist=true`).

3. **Run the application**
   ```bash
   ./mvnw spring-boot:run
   ```
   On Windows:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

4. **Open the dashboard**

   Visit [http://localhost:8080](http://localhost:8080) in your browser.

   > **Tip:** Sync at least `2y` of daily history for accurate `200D EMA` and `10W / 20W EMA` calculations (the screener requires at least 201 daily candles and 20 weekly closes per symbol).

---

## REST API Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/screener` | Run custom technical & swing filters |
| `GET` | `/api/screener/preset/{presetName}` | Run preset (`bullish-stack`, `pullback`, `crossover`, `any-setup`) |
| `POST` | `/api/candles/sync?symbol=RELIANCE&range=2y` | Sync daily candles for a single NSE symbol |
| `POST` | `/api/candles/sync-batch?range=2y` | Batch-sync a JSON array of symbols |
| `GET` | `/api/watchlist` | List all watchlist items |
| `GET` | `/api/watchlist/tracked` | List watchlist with latest close & % to target |
| `POST` | `/api/watchlist` | Add or update a watchlist item |
| `POST` | `/api/watchlist/refresh` | Sync latest `5d` prices for active watchlist items |
| `DELETE` | `/api/watchlist/{id}` | Remove a watchlist item |
| `GET` | `/api/alerts` | List triggered alerts (newest first) |
| `DELETE` | `/api/alerts/{id}` | Delete a single alert |
| `DELETE` | `/api/alerts` | Clear all triggered alerts |
