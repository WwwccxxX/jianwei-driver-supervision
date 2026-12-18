import com.jianwei.supervision.common.TripSafetyScoreCalculator;
import com.jianwei.supervision.entity.ViolationRecord;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScoreCheck {
    private static ViolationRecord v(int type, int level) {
        return new ViolationRecord(type, level);
    }

    private static void verify(String id, List<ViolationRecord> data, double penalty, double expected) {
        double observed = TripSafetyScoreCalculator.calculateScore(data);
        Map<String,Object> details = TripSafetyScoreCalculator.buildBreakdown(data);
        int count = data == null ? 0 : data.size();
        boolean ok = Double.compare(observed, expected) == 0
                && details.get("violationCount").equals(count)
                && details.get("totalPenalty").equals(penalty)
                && details.get("score").equals(observed);
        String input = data == null ? "null" : data.stream()
                .map(v -> "(" + v.getViolationType() + "," + v.getDangerLevel() + ")")
                .toList().toString();
        System.out.printf(Locale.ROOT,"%s\t%s\t%.2f\t%.2f\t%.2f\t%s%n",
              id, input, details.get("totalPenalty"), expected, observed, ok ? "PASS" : "FAIL");
        if (!ok) throw new AssertionError(id);
    }

    public static void main(String[] args) {
        System.out.println("ID\t(type,level)\ttotalPenalty\texpected\tobserved\tresult");
        verify("S01", null, 0, 100);
        verify("S02", List.of(), 0, 100);
        verify("S03", List.of(v(1,1)), 12, 88);
        verify("S04", List.of(v(3,2)), 9.45, 90.55);
        verify("S05", List.of(v(4,3)), 14.40, 85.60);
        verify("S06", List.of(v(1,4)), 28.80, 71.20);
        verify("S07", List.of(v(2,1)), 6, 94);
        verify("S08", List.of(v(1,3),v(4,2)), 32.40, 67.60);
        verify("S09", List.of(v(1,1),v(1,1),v(4,1),v(4,1)), 40, 60);
        verify("S10", List.of(v(1,3),v(4,2),v(4,1)), 40.40, 59.60);
        verify("S11", List.of(v(1,4),v(1,4),v(1,4),v(1,4)), 115.20, 0);
        verify("S12", List.of(v(3,9)), 7, 93);
    }
}
