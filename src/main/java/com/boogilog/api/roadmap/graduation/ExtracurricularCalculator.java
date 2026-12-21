package com.boogilog.api.roadmap.graduation;

import com.boogilog.api.roadmap.completion.ProgramCompletion;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 비교과 포인트 계산 (순수 로직).
 * 학기당 cap(200P)까지만 인정하고, 넘친 포인트는 cap 한도로 다음 학기에 이월한다.
 * 이월분도 다음 학기 인정 한도(200P) 안에서만 인정된다고 본다 (학교 확인 필요한 해석).
 */
public final class ExtracurricularCalculator {

    private ExtracurricularCalculator() {
    }

    public record Result(double earnedTotal, double recognizedTotal, double recognizedThisSemester,
                         double carryOver) {
    }

    public static Result calculate(List<ProgramCompletion> completions, Term current, Double cap) {
        Map<Term, Double> byTerm = new TreeMap<>();
        double earnedTotal = 0;
        for (ProgramCompletion p : completions) {
            double pts = p.getEarnedPoints().doubleValue();
            earnedTotal += pts;
            byTerm.merge(new Term(p.getAcademicYear(), p.getSemester()), pts, Double::sum);
        }
        if (byTerm.isEmpty()) {
            return new Result(0, 0, 0, 0);
        }
        if (cap == null) { // 학기 한도가 확인 안 됐으면 받은 만큼 그대로
            double thisSem = byTerm.getOrDefault(current, 0.0);
            return new Result(earnedTotal, earnedTotal, thisSem, 0);
        }
        Term first = byTerm.keySet().iterator().next();
        Term last = current.compareTo(first) >= 0 ? current : first;
        double carry = 0;
        double recognizedTotal = 0;
        double thisSemester = 0;
        for (Term t = first; t.compareTo(last) <= 0; t = t.next()) {
            double available = byTerm.getOrDefault(t, 0.0) + carry;
            double recognized = Math.min(cap, available);
            carry = Math.min(cap, available - recognized);
            recognizedTotal += recognized;
            if (t.equals(current)) {
                thisSemester = recognized;
            }
        }
        // 현재 학기 이후로 잡힌 기록은 아직 인정 전이라 earnedTotal 에만 들어간다
        return new Result(earnedTotal, recognizedTotal, thisSemester, carry);
    }
}
