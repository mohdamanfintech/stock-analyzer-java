import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Stock price analyzer with a moving-average crossover backtest.
 *
 * Usage:
 *   java StockAnalyzer --demo
 *   java StockAnalyzer prices.csv [shortWindow longWindow]
 *
 * The CSV needs one price per line (a header row is allowed). If a line has
 * several comma-separated values, the last one is used as the price.
 */
public class StockAnalyzer {

    static final int TRADING_DAYS = 252;

    /** SYNTHETIC prices from geometric Brownian motion. Random numbers, not real data. */
    public static double[] generateDemoPrices(int days, long seed) {
        Random rng = new Random(seed);
        double mu = 0.12, vol = 0.25, dt = 1.0 / TRADING_DAYS;
        double[] prices = new double[days];
        prices[0] = 100.0;
        for (int i = 1; i < days; i++) {
            double z = rng.nextGaussian();
            prices[i] = prices[i - 1]
                    * Math.exp((mu - 0.5 * vol * vol) * dt + vol * Math.sqrt(dt) * z);
        }
        return prices;
    }

    public static double[] loadPrices(Path file) throws IOException {
        List<Double> values = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split(",");
            try {
                values.add(Double.parseDouble(parts[parts.length - 1].trim()));
            } catch (NumberFormatException e) {
                // header row or bad line: skip
            }
        }
        if (values.size() < 3) {
            throw new IllegalArgumentException("need at least 3 prices");
        }
        double[] prices = new double[values.size()];
        for (int i = 0; i < prices.length; i++) {
            prices[i] = values.get(i);
        }
        return prices;
    }

    public static double[] dailyReturns(double[] prices) {
        double[] r = new double[prices.length - 1];
        for (int i = 0; i < r.length; i++) {
            r[i] = prices[i + 1] / prices[i] - 1;
        }
        return r;
    }

    public static double mean(double[] x) {
        double sum = 0;
        for (double v : x) {
            sum += v;
        }
        return sum / x.length;
    }

    /** Sample standard deviation. */
    public static double stdDev(double[] x) {
        double m = mean(x), sum = 0;
        for (double v : x) {
            sum += (v - m) * (v - m);
        }
        return Math.sqrt(sum / (x.length - 1));
    }

    public static double annualizedReturn(double[] returns) {
        double growth = 1;
        for (double r : returns) {
            growth *= 1 + r;
        }
        return Math.pow(growth, (double) TRADING_DAYS / returns.length) - 1;
    }

    public static double annualizedVolatility(double[] returns) {
        return stdDev(returns) * Math.sqrt(TRADING_DAYS);
    }

    public static double sharpeRatio(double[] returns, double riskFree) {
        return (annualizedReturn(returns) - riskFree) / annualizedVolatility(returns);
    }

    /** Largest peak-to-trough fall as a negative fraction. */
    public static double maxDrawdown(double[] prices) {
        double peak = prices[0], worst = 0;
        for (double p : prices) {
            peak = Math.max(peak, p);
            worst = Math.min(worst, (p - peak) / peak);
        }
        return worst;
    }

    /** Simple moving average. The first (window - 1) values are NaN. */
    public static double[] sma(double[] prices, int window) {
        if (window < 1 || window > prices.length) {
            throw new IllegalArgumentException("window must be between 1 and the number of prices");
        }
        double[] out = new double[prices.length];
        double sum = 0;
        for (int i = 0; i < prices.length; i++) {
            sum += prices[i];
            if (i >= window) {
                sum -= prices[i - window];
            }
            out[i] = (i >= window - 1) ? sum / window : Double.NaN;
        }
        return out;
    }

    /**
     * Moving-average crossover strategy: hold the stock while the short average is
     * above the long average, otherwise stay in cash. The signal on day i is used
     * for the return from day i to day i + 1, so it never looks into the future.
     * Returns the strategy's daily returns. No fees or taxes.
     */
    public static double[] crossoverStrategyReturns(double[] prices, int shortWindow, int longWindow) {
        if (shortWindow >= longWindow) {
            throw new IllegalArgumentException("short window must be smaller than long window");
        }
        double[] shortMa = sma(prices, shortWindow);
        double[] longMa = sma(prices, longWindow);
        double[] out = new double[prices.length - 1];
        for (int i = 0; i < out.length; i++) {
            boolean invested = !Double.isNaN(longMa[i]) && shortMa[i] > longMa[i];
            out[i] = invested ? prices[i + 1] / prices[i] - 1 : 0.0;
        }
        return out;
    }

    private static void report(double[] prices, int shortWindow, int longWindow) {
        double[] r = dailyReturns(prices);
        double riskFree = 0.06;
        System.out.printf("Days of data        : %d%n", prices.length);
        System.out.printf("Annual return       : %.1f%%%n", annualizedReturn(r) * 100);
        System.out.printf("Annual volatility   : %.1f%%%n", annualizedVolatility(r) * 100);
        System.out.printf("Sharpe ratio (6%% rf): %.2f%n", sharpeRatio(r, riskFree));
        System.out.printf("Maximum drawdown    : %.1f%%%n", maxDrawdown(prices) * 100);

        double[] s = crossoverStrategyReturns(prices, shortWindow, longWindow);
        System.out.printf("%nSMA %d/%d crossover strategy vs buy and hold%n", shortWindow, longWindow);
        System.out.printf("  Buy and hold : return %.1f%%, volatility %.1f%%%n",
                annualizedReturn(r) * 100, annualizedVolatility(r) * 100);
        double sVol = annualizedVolatility(s);
        System.out.printf("  Crossover    : return %.1f%%, volatility %.1f%%%n",
                annualizedReturn(s) * 100, sVol * 100);
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            System.out.println("Usage: java StockAnalyzer --demo");
            System.out.println("       java StockAnalyzer prices.csv [shortWindow longWindow]");
            return;
        }
        int shortWindow = 20, longWindow = 50;
        double[] prices;
        try {
            if (args[0].equals("--demo")) {
                System.out.println("Using SYNTHETIC demo data (random numbers, not real prices)\n");
                prices = generateDemoPrices(756, 42);
            } else {
                prices = loadPrices(Path.of(args[0]));
                if (args.length >= 3) {
                    shortWindow = Integer.parseInt(args[1]);
                    longWindow = Integer.parseInt(args[2]);
                }
            }
            report(prices, shortWindow, longWindow);
        } catch (IOException e) {
            System.out.println("Error: could not read file: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
}
