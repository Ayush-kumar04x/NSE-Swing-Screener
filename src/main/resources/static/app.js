const API_BASE = "/api";
let activePreset = "all";
let watchedSymbols = new Set();

document.addEventListener("DOMContentLoaded", async () => {
    bindEvents();
    await loadWatchlist();
    await loadScreener();
    await loadAlerts();
});

function bindEvents() {
    document.getElementById("btnSyncBatch").addEventListener("click", handleBatchSync);
    document.getElementById("btnRunScreener").addEventListener("click", () => {
        activePreset = "all";
        updatePresetButtons();
        loadScreener();
    });

    document.getElementById("btnResetFilters").addEventListener("click", () => {
        document.getElementById("minRsi").value = 0;
        document.getElementById("maxRsi").value = 100;
        document.querySelectorAll(".checkbox-group input[type='checkbox']").forEach(cb => cb.checked = false);
        activePreset = "all";
        updatePresetButtons();
        loadScreener();
    });

    document.querySelectorAll(".btn-preset").forEach(btn => {
        btn.addEventListener("click", () => {
            activePreset = btn.dataset.preset;
            updatePresetButtons();
            loadScreener();
        });
    });

    document.getElementById("watchlistForm").addEventListener("submit", handleAddWatchlist);
    document.getElementById("btnRefreshWatchlist").addEventListener("click", loadWatchlist);
    document.getElementById("btnRefreshAlerts").addEventListener("click", loadAlerts);

    const btnSyncWatchlist = document.getElementById("btnSyncWatchlist");
    if (btnSyncWatchlist) {
        btnSyncWatchlist.addEventListener("click", handleSyncWatchlistPrices);
    }

    const btnClearAlerts = document.getElementById("btnClearAlerts");
    if (btnClearAlerts) {
        btnClearAlerts.addEventListener("click", clearAllAlerts);
    }
}

function updatePresetButtons() {
    document.querySelectorAll(".btn-preset").forEach(btn => {
        btn.classList.toggle("active", btn.dataset.preset === activePreset);
    });
}

function setStatus(text, type = "neutral") {
    const badge = document.getElementById("statusBadge");
    badge.textContent = text;
    badge.className = `badge badge-${type}`;
}

async function handleBatchSync() {
    const rawInput = document.getElementById("syncSymbols").value;
    const range = document.getElementById("syncRange").value;
    const btn = document.getElementById("btnSyncBatch");
    const output = document.getElementById("syncOutput");

    const symbols = rawInput
        .split(",")
        .map(s => s.trim().toUpperCase())
        .filter(Boolean);

    if (symbols.length === 0) {
        alert("Enter at least one NSE symbol.");
        return;
    }

    btn.disabled = true;
    btn.textContent = "Syncing...";
    setStatus(`Syncing ${symbols.length} tickers...`, "amber");
    output.classList.remove("hidden");
    output.textContent = "Fetching daily candles from Yahoo Finance...";

    try {
        const res = await fetch(`${API_BASE}/candles/sync-batch?range=${encodeURIComponent(range)}`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(symbols)
        });

        const data = await res.json();
        if (!res.ok) throw new Error(data.error || "Sync failed");

        const syncedEntries = Object.entries(data.synced || {})
            .map(([sym, count]) => `${sym}: +${count} rows`)
            .join(" | ");
        const failedEntries = Object.entries(data.failed || {})
            .map(([sym, err]) => `${sym} (${err})`)
            .join(", ");

        output.textContent = `Synced: ${syncedEntries || "None"}${failedEntries ? "\nFailed: " + failedEntries : ""}`;
        setStatus("Sync Complete", "green");
        await loadScreener();
    } catch (err) {
        output.textContent = `Error: ${err.message}`;
        setStatus("Sync Error", "red");
    } finally {
        btn.disabled = false;
        btn.textContent = "Sync Tickers";
    }
}

async function loadScreener() {
    setStatus("Screening...", "amber");
    const tbody = document.getElementById("screenerBody");

    let url = "";
    if (activePreset !== "all") {
        url = `${API_BASE}/screener/preset/${encodeURIComponent(activePreset)}`;
    } else {
        const params = new URLSearchParams({
            minRsi: document.getElementById("minRsi").value || 0,
            maxRsi: document.getElementById("maxRsi").value || 100,
            above10Ema1D: document.getElementById("above10Ema1D").checked,
            above20Ema1D: document.getElementById("above20Ema1D").checked,
            above50Ema: document.getElementById("above50Ema").checked,
            above200Ema: document.getElementById("above200Ema").checked,
            above10Ema1W: document.getElementById("above10Ema1W") ? document.getElementById("above10Ema1W").checked : false,
            above20Ema1W: document.getElementById("above20Ema1W") ? document.getElementById("above20Ema1W").checked : false,
            volumeBreakout: document.getElementById("volumeBreakout").checked
        });
        url = `${API_BASE}/screener?${params.toString()}`;
    }

    try {
        const res = await fetch(url);
        const stocks = await res.json();
        if (!res.ok) throw new Error(stocks.error || "Failed to load screener");

        document.getElementById("resultCount").textContent = stocks.length;
        renderScreenerTable(stocks);
        setStatus("Live", "green");
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="11" class="empty-cell">Error: ${escapeHtml(err.message)}</td></tr>`;
        setStatus("Error", "red");
    }
}

function renderScreenerTable(stocks) {
    const tbody = document.getElementById("screenerBody");
    if (!stocks || stocks.length === 0) {
        tbody.innerHTML = `<tr><td colspan="11" class="empty-cell">No stocks matched the selected criteria. Try syncing 2y history or relaxing filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = stocks.map(s => {
        const setupHtml = (s.matchedSetups && s.matchedSetups.length > 0)
            ? s.matchedSetups.map(tag => `<span class="badge badge-green">${formatSetupLabel(tag)}</span>`).join("")
            : `<span class="badge badge-neutral">—</span>`;

        const volClass = s.volumeRatio20D >= 1.5 ? "badge badge-amber" : "";
        const isWatched = watchedSymbols.has(s.symbol);

        const addBtnHtml = isWatched
            ? `<button class="btn btn-ghost btn-sm" disabled>✓ Added</button>`
            : `<button class="btn btn-primary btn-sm" onclick="quickAddWatchlist('${escapeHtml(s.symbol)}', ${s.closePrice})">+ Add</button>`;

        const watchChartBtnHtml = renderWatchLink(s.symbol, "Open TradingView Chart");

        return `
            <tr>
                <td class="symbol-cell">${escapeHtml(s.symbol)}</td>
                <td>${escapeHtml(s.latestDate || "")}</td>
                <td class="num"><strong>${formatNum(s.closePrice)}</strong></td>
                <td class="num ${priceVsEmaClass(s.closePrice, s.ema10_1D)}">${formatNum(s.ema10_1D)}</td>
                <td class="num ${priceVsEmaClass(s.closePrice, s.ema20_1D)}">${formatNum(s.ema20_1D)}</td>
                <td class="num ${priceVsEmaClass(s.closePrice, s.ema50_1D)}">${formatNum(s.ema50_1D)}</td>
                <td class="num ${priceVsEmaClass(s.closePrice, s.ema200_1D)}">${formatNum(s.ema200_1D)}</td>
                <td class="num">${formatNum(s.rsi14_1D)}</td>
                <td class="num"><span class="${volClass}">${formatNum(s.volumeRatio20D)}x</span></td>
                <td><div class="setup-tags">${setupHtml}</div></td>
                <td>
                    <div class="action-btns">
                        ${addBtnHtml}
                        ${watchChartBtnHtml}
                    </div>
                </td>
            </tr>
        `;
    }).join("");
}

function buildTradingViewUrl(rawSymbol) {
    const normalized = String(rawSymbol || "").trim().toUpperCase();
    const cleanTicker = normalized.replace(/\.(NS|BO)$/, "");
    const exchangePrefix = normalized.endsWith(".BO") ? "BSE" : "NSE";
    return `https://www.tradingview.com/chart/?symbol=${exchangePrefix}%3A${encodeURIComponent(cleanTicker)}`;
}

function renderWatchLink(rawSymbol, title = "Open Chart") {
    if (!rawSymbol) return "";
    return `<a class="btn btn-ghost btn-sm" href="${escapeHtml(buildTradingViewUrl(rawSymbol))}" target="_blank" rel="noopener noreferrer" title="${escapeHtml(title)}">Watch</a>`;
}

function openTradingChart(rawSymbol) {
    if (!rawSymbol) return;
    // window.open with "noopener,noreferrer" returns null by spec even when the tab opens.
    window.open(buildTradingViewUrl(rawSymbol), "_blank", "noopener,noreferrer");
}

function priceVsEmaClass(close, ema) {
    if (!close || !ema) return "";
    return close > ema ? "above-ema" : "below-ema";
}

function formatSetupLabel(tag) {
    const labels = {
        "BULLISH_EMA_STACK": "Bullish Stack",
        "PULLBACK_10_20_EMA": "10/20 Pullback",
        "FRESH_10_20_CROSSOVER": "10/20 Cross"
    };
    return labels[tag] || tag;
}

async function quickAddWatchlist(symbol, closePrice) {
    const payload = {
        symbol: symbol,
        targetPrice: Number((closePrice * 1.08).toFixed(2)),
        stopLoss: Number((closePrice * 0.96).toFixed(2))
    };

    try {
        setStatus(`Adding ${symbol}...`, "amber");
        const res = await fetch(`${API_BASE}/watchlist`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
            throw new Error(data.error || data.message || `HTTP ${res.status} while saving ${symbol}`);
        }

        await loadWatchlist();
        await loadScreener();
        setStatus(`Added ${symbol} to Watchlist`, "green");
    } catch (err) {
        alert(`Could not add ${symbol}: ${err.message}`);
        setStatus("Error", "red");
    }
}

async function handleAddWatchlist(e) {
    e.preventDefault();
    let symbol = document.getElementById("wlSymbol").value.trim().toUpperCase();
    if (!symbol.includes(".")) symbol += ".NS";

    const payload = {
        symbol: symbol,
        targetPrice: parseFloat(document.getElementById("wlTarget").value),
        stopLoss: parseFloat(document.getElementById("wlStopLoss").value)
    };

    try {
        const res = await fetch(`${API_BASE}/watchlist`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
            throw new Error(data.error || data.message || `HTTP ${res.status}`);
        }

        document.getElementById("watchlistForm").reset();
        await loadWatchlist();
        await loadScreener();
    } catch (err) {
        alert(`Could not add ${symbol}: ${err.message}`);
    }
}

async function handleSyncWatchlistPrices() {
    const btn = document.getElementById("btnSyncWatchlist");
    btn.disabled = true;
    btn.textContent = "Syncing...";
    setStatus("Refreshing Watchlist...", "amber");

    try {
        const res = await fetch(`${API_BASE}/watchlist/refresh`, { method: "POST" });
        if (!res.ok) throw new Error("Failed to refresh watchlist prices");
        await loadWatchlist();
        await loadAlerts();
        setStatus("Watchlist Updated", "green");
    } catch (err) {
        alert(err.message);
        setStatus("Error", "red");
    } finally {
        btn.disabled = false;
        btn.textContent = "Sync Live Prices";
    }
}

async function deleteWatchlistItem(id) {
    if (id === undefined || id === null) return;
    try {
        const res = await fetch(`${API_BASE}/watchlist/${id}`, { method: "DELETE" });
        if (res.status === 404) {
            await loadWatchlist();
            await loadScreener();
            return;
        }
        if (!res.ok) throw new Error("Could not delete item");
        await loadWatchlist();
        await loadScreener();
    } catch (err) {
        alert(err.message);
    }
}

async function loadWatchlist() {
    const tbody = document.getElementById("watchlistBody");
    try {
        let res = await fetch(`${API_BASE}/watchlist/tracked`);
        if (!res.ok) {
            res = await fetch(`${API_BASE}/watchlist`);
        }
        const items = await res.json();

        watchedSymbols = new Set((items || []).map(w => w.symbol));
        const countEl = document.getElementById("watchlistCount");
        if (countEl) countEl.textContent = items.length;

        if (!items || items.length === 0) {
            tbody.innerHTML = `<tr><td colspan="7" class="empty-cell">No stocks in Watchlist yet. Click "+ Add" on any stock above.</td></tr>`;
            return;
        }

        tbody.innerHTML = items.map(w => {
            const pk = w.id ?? w.watchlistId;
            const hasTracked = w.currentPrice !== undefined;
            if (!hasTracked) {
                return `
                    <tr>
                        <td class="symbol-cell">${escapeHtml(w.symbol)}</td>
                        <td class="num">—</td>
                        <td class="num">${formatNum(w.targetPrice)}</td>
                        <td class="num">${formatNum(w.stopLoss)}</td>
                        <td class="num">—</td>
                        <td><span class="badge ${w.isActive ? "badge-green" : "badge-neutral"}">${w.isActive ? "Tracking" : "Triggered"}</span></td>
                        <td>
                            <div class="action-btns">
                                ${renderWatchLink(w.symbol, "Open Chart")}
                                <button class="btn btn-ghost btn-sm" onclick="deleteWatchlistItem(${pk})">✕</button>
                            </div>
                        </td>
                    </tr>
                `;
            }

            const targetDiff = w.toTargetPct >= 0 ? `+${w.toTargetPct.toFixed(2)}%` : `${w.toTargetPct.toFixed(2)}%`;
            const diffClass = w.toTargetPct <= 0 ? "above-ema" : "";

            return `
                <tr>
                    <td class="symbol-cell">${escapeHtml(w.symbol)}</td>
                    <td class="num"><strong>${formatNum(w.currentPrice)}</strong></td>
                    <td class="num">${formatNum(w.targetPrice)}</td>
                    <td class="num">${formatNum(w.stopLoss)}</td>
                    <td class="num ${diffClass}">${targetDiff}</td>
                    <td><span class="badge ${w.isActive ? "badge-green" : "badge-neutral"}">${w.isActive ? "Tracking" : "Triggered"}</span></td>
                    <td>
                        <div class="action-btns">
                            ${renderWatchLink(w.symbol, "Open Chart")}
                            <button class="btn btn-ghost btn-sm" onclick="deleteWatchlistItem(${pk})" title="Remove">✕</button>
                        </div>
                    </td>
                </tr>
            `;
        }).join("");
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" class="empty-cell">Error loading watchlist.</td></tr>`;
    }
}

async function loadAlerts() {
    const tbody = document.getElementById("alertsBody");
    try {
        const res = await fetch(`${API_BASE}/alerts`);
        const alerts = await res.json();

        const countEl = document.getElementById("alertsCount");
        if (countEl) countEl.textContent = alerts.length;

        if (!alerts || alerts.length === 0) {
            tbody.innerHTML = `<tr><td colspan="4" class="empty-cell">No alerts triggered yet.</td></tr>`;
            return;
        }
        tbody.innerHTML = alerts.map(a => {
            const pk = a.id ?? a.alertId;
            return `
                <tr>
                    <td class="symbol-cell">${escapeHtml(a.symbol || "")}</td>
                    <td>${escapeHtml(a.message || "")}</td>
                    <td>${escapeHtml(a.triggeredAt || "")}</td>
                    <td>
                        <button class="btn btn-ghost btn-sm" onclick="deleteAlert(${pk})" title="Remove Alert">✕</button>
                    </td>
                </tr>
            `;
        }).join("");
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="4" class="empty-cell">Error loading alerts.</td></tr>`;
    }
}

async function deleteAlert(id) {
    if (id === undefined || id === null) {
        alert("Alert ID is missing in JSON response. Check Alert.java primary key field.");
        return;
    }
    try {
        const res = await fetch(`${API_BASE}/alerts/${id}`, { method: "DELETE" });
        if (res.status === 404) {
            await loadAlerts();
            return;
        }
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
            throw new Error(data.error || data.message || `HTTP ${res.status} - restart Spring Boot if endpoint was just added`);
        }
        await loadAlerts();
    } catch (err) {
        alert(`Could not delete alert: ${err.message}`);
    }
}

async function clearAllAlerts() {
    try {
        const res = await fetch(`${API_BASE}/alerts`, { method: "DELETE" });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
            throw new Error(data.error || data.message || `HTTP ${res.status} - restart Spring Boot if endpoint was just added`);
        }
        await loadAlerts();
    } catch (err) {
        alert(`Could not clear alerts: ${err.message}`);
    }
}

function formatNum(val) {
    if (val === null || val === undefined || isNaN(val)) return "—";
    return Number(val).toFixed(2);
}

function escapeHtml(str) {
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;");
}