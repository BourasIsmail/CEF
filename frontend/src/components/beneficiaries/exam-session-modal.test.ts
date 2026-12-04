import { describe, expect, it } from "vitest";
import { mentionLevel, previewSession } from "./exam-session-modal";

const base = { absent: false, modulesAverage: "12", finalExamGrade: "14", overallAverage: "13", passThreshold: "10" };

describe("previewSession", () => {
  it("réussite avec mention quand les 3 moyennes sont saisies et cohérentes", () => {
    const r = previewSession(base);
    expect(r.result).toBe("PASSED");
    expect(r.mention).toBe(2);
    expect(r.inconsistent).toBe(false);
  });

  it("échec sous le seuil, sans mention", () => {
    const r = previewSession({ ...base, modulesAverage: "8", finalExamGrade: "9", overallAverage: "8.5" });
    expect(r.result).toBe("FAILED");
    expect(r.mention).toBe(0);
  });

  it("absent l'emporte ; moyenne manquante = incomplet", () => {
    expect(previewSession({ ...base, absent: true }).result).toBe("ABSENT");
    expect(previewSession({ ...base, overallAverage: "" }).result).toBe("INCOMPLETE");
  });

  it("signale une moyenne générale différente de (modules + final) / 2", () => {
    expect(previewSession({ ...base, overallAverage: "15" }).inconsistent).toBe(true);
  });

  it("échelle des mentions", () => {
    expect([9.99, 10, 12, 14, 16].map(mentionLevel)).toEqual([0, 1, 2, 3, 4]);
  });
});
