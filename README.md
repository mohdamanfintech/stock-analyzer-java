# Stock Analyzer (Java)

A Java command-line tool that measures the risk and return of a stock from its daily prices and tests a simple trading rule, the **moving-average crossover**, against just buying and holding.

It uses only the Java standard library.

## What it calculates

| Measure | Meaning |
| --- | --- |
| Annual return | Yearly growth rate, compounded (geometric) |
| Annual volatility | Yearly standard deviation of daily returns |
| Sharpe ratio | Return above a 6% risk-free rate, per unit of volatility |
| Maximum drawdown | Largest fall from a peak to a later low |
| SMA crossover backtest | Holds the stock when the short moving average is above the long one, otherwise stays in cash, and compares that with buy and hold |

## Requirements

- Java 11 or newer (JDK)

## Usage

```bash
# Try it on built-in SYNTHETIC data
java StockAnalyzer.java --demo

# Use your own prices: one price per line, or a CSV whose last column is the price
java StockAnalyzer.java prices.csv

# Choose the moving-average windows (default 20 and 50 days)
java StockAnalyzer.java prices.csv 10 30
```

The CSV can have a header row, for example:

```
date,close
2026-01-01,100.50
2026-01-02,101.25
```

The demo uses **synthetic prices** (random numbers from geometric Brownian motion with a fixed seed). They are not real market data.

### Example output (demo data)

```
Days of data        : 756
Annual return       : 47.3%
Annual volatility   : 24.9%
Sharpe ratio (6% rf): 1.66
Maximum drawdown    : -23.5%

SMA 20/50 crossover strategy vs buy and hold
  Buy and hold : return 47.3%, volatility 24.9%
  Crossover    : return 29.2%, volatility 20.3%
```

## What the example shows

On this random data the crossover rule earned less than buy and hold but had lower volatility, because it spends part of the time in cash. The result depends entirely on the random seed. One backtest on one price series proves nothing, which is the main lesson of backtesting.

## How it works

- **Daily return:** today's price / yesterday's price - 1
- **Annual return:** (product of (1 + daily return)) ^ (252 / days) - 1
- **Volatility:** sample standard deviation of daily returns x sqrt(252)
- **Sharpe ratio:** (annual return - risk-free rate) / volatility
- **Max drawdown:** lowest value of (price - running peak) / running peak
- **Moving average:** mean of the last N prices, calculated with a running sum
- **Crossover rule:** the signal on day i decides the position for the return from day i to day i + 1, so the backtest never uses future prices (no look-ahead bias)

## Run the tests

```bash
javac StockAnalyzer.java StockAnalyzerTest.java
java StockAnalyzerTest
```

The 12 tests cover returns, drawdown, moving averages, annualization, standard deviation, repeatable demo data, the crossover rule, and CSV loading with bad input.

## Project structure

```
StockAnalyzer.java       calculations, backtest and command-line interface
StockAnalyzerTest.java   tests (no external libraries)
```

## Limitations

- The backtest ignores brokerage fees, taxes and slippage
- The strategy is either fully invested or fully in cash
- Past performance does not predict future results
- For learning only, not financial advice

## Ideas to extend

- Test on real Indian stock prices exported from NSE or Yahoo Finance
- Add RSI and Bollinger Bands
- Include transaction costs in the backtest
- Move the tests to JUnit and add a Maven build
- Plot prices and signals with JavaFX or by exporting a CSV

## License

MIT. See the [LICENSE](LICENSE) file.
