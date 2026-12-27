package client.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The stations and cities of the sample data, with their coordinates. */
public final class Stations {

    private static final Map<String, double[]> COORDINATES = new LinkedHashMap<>();

    static {
        COORDINATES.put("Haifa", new double[]{32.79, 34.99});
        COORDINATES.put("Nesher", new double[]{32.77, 35.04});
        COORDINATES.put("Acre", new double[]{32.93, 35.08});
        COORDINATES.put("Karmiel", new double[]{32.92, 35.30});
        COORDINATES.put("Afula", new double[]{32.61, 35.29});
        COORDINATES.put("Hadera", new double[]{32.43, 34.92});
        COORDINATES.put("Netanya", new double[]{32.33, 34.86});
        COORDINATES.put("Tel Aviv", new double[]{32.08, 34.78});
    }

    private Stations() {
    }

    public static List<String> all() {
        return List.copyOf(COORDINATES.keySet());
    }

    /** Approximate distance in kilometres (111 km per degree of latitude, 94 per degree of longitude here). */
    public static long distanceKm(String from, String to) {
        double[] a = COORDINATES.get(from);
        double[] b = COORDINATES.get(to);
        return Math.round(Math.hypot((a[0] - b[0]) * 111, (a[1] - b[1]) * 94)) + 2;
    }
}
