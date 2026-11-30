import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Plain Java tests with no external libraries. Compile both files, then run StockAnalyzerTest. */
public class StockAnalyzerTest {
    private static int failures = 0;

    private static void check(boolean condition, String name) {
        if (condition) {
            System.out.println("PASS  " + name);
        } else {
            System.out.println("FAIL  " + name);
            failures++;
        }
    }

    private static boolean close(double a, double b, double tol) {
        return Math.abs(a - b) <= tol;
    }

    private static boolean throwsError(Runnable r) {
        try {
            r.run();
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    public static void main(String[] args) throws IOException {
        double[] prices = {100, 110, 99};
        double[] r = StockAnalyzer.dailyReturns(prices);
        check(close(r[0], 0.10, 1e-12) && close(r[1], -0.10, 1e-12), "daily returns");

        check(close(StockAnalyzer.maxDrawdown(new double[] {100, 120, 60, 90}), -0.5, 1e-12),
                "max drawdown");
        check(StockAnalyzer.maxDrawdown(new double[] {1, 2, 3}) == 0.0, "no drawdown in rising prices");

        double[] sma = StockAnalyzer.sma(new double[] {1, 2, 3, 4, 5}, 3);
        check(Double.isNaN(sma[0]) && Double.isNaN(sma[1]) && close(sma[2], 2, 1e-12)
                && close(sma[4], 4, 1e-12), "moving average");
        check(throwsError(() -> StockAnalyzer.sma(new double[] {1, 2}, 5)), "sma rejects bad window");

        double daily = Math.pow(1.12, 1.0 / StockAnalyzer.TRADING_DAYS) - 1;
        double[] constant = new double[StockAnalyzer.TRADING_DAYS];
        java.util.Arrays.fill(constant, daily);
        check(close(StockAnalyzer.annualizedReturn(constant), 0.12, 1e-9), "annualized return");
        check(close(StockAnalyzer.stdDev(new double[] {2, 4, 4, 4, 5, 5, 7, 9}), 2.138089935, 1e-6),
                "sample standard deviation");

        double[] a = StockAnalyzer.generateDemoPrices(100, 7);
        double[] b = StockAnalyzer.generateDemoPrices(100, 7);
        check(java.util.Arrays.equals(a, b) && a.length == 100 && a[0] == 100.0, "demo data repeatable");

        double[] rising = new double[200];
        for (int i = 0; i < rising.length; i++) {
            rising[i] = 100 + i;
        }
        double[] strat = StockAnalyzer.crossoverStrategyReturns(rising, 5, 20);
        check(strat[0] == 0.0 && strat[strat.length - 1] > 0, "crossover stays out then enters an uptrend");
        check(throwsError(() -> StockAnalyzer.crossoverStrategyReturns(rising, 20, 5)),
                "crossover rejects bad windows");

        Path tmp = Files.createTempFile("prices", ".csv");
        try {
            Files.writeString(tmp, "date,close\n2026-01-01,100.5\n2026-01-02,101.5\n2026-01-03,99\n");
            double[] loaded = StockAnalyzer.loadPrices(tmp);
            check(loaded.length == 3 && loaded[0] == 100.5 && loaded[2] == 99.0, "load CSV with header");
            Files.writeString(tmp, "100\n101\n");
            check(throwsError(() -> {
                try {
                    StockAnalyzer.loadPrices(tmp);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }), "load rejects too few prices");
        } finally {
            Files.deleteIfExists(tmp);
        }

        System.out.println(failures == 0 ? "All tests passed" : failures + " test(s) failed");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
