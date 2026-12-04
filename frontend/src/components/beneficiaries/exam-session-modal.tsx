"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { Button } from "@/components/ui/button";
import { Checkbox, Field, Input } from "@/components/ui/form";
import { Modal } from "@/components/ui/modal";
import { Spinner } from "@/components/ui/states";
import { useToast } from "@/components/ui/toast";
import { api } from "@/lib/api";
import { errorText } from "@/lib/errors";
import { applyServerErrors } from "@/lib/form";
import { useI18n, type MessageKey } from "@/lib/i18n";
import type { Bulletin, SessionType } from "@/lib/types";

interface Values {
  examNumber: string;
  absent: boolean;
  modulesAverage: string;
  finalExamGrade: string;
  overallAverage: string;
  passThreshold: string;
}

const isNum = (x: string) => x !== "" && !Number.isNaN(Number(x));

/** Aperçu du résultat et incohérence éventuelle ; le serveur calcule et fait foi. */
export function previewSession(v: { absent: boolean; modulesAverage: string; finalExamGrade: string; overallAverage: string; passThreshold: string }): {
  result: "ABSENT" | "INCOMPLETE" | "PASSED" | "FAILED"; mention: 0 | 1 | 2 | 3 | 4; inconsistent: boolean;
} {
  if (v.absent) return { result: "ABSENT", mention: 0, inconsistent: false };
  if (!isNum(v.modulesAverage) || !isNum(v.finalExamGrade) || !isNum(v.overallAverage)) return { result: "INCOMPLETE", mention: 0, inconsistent: false };
  const overall = Number(v.overallAverage);
  const threshold = isNum(v.passThreshold) ? Number(v.passThreshold) : 10;
  const inconsistent = Math.abs(overall - (Number(v.modulesAverage) + Number(v.finalExamGrade)) / 2) > 0.01;
  const passed = overall >= threshold;
  return { result: passed ? "PASSED" : "FAILED", mention: passed ? mentionLevel(overall) : 0, inconsistent };
}

/** Échelle des mentions du serveur (MentionScale), pour l'aperçu : 4 = très bien … 1 = passable, 0 = aucune. */
export function mentionLevel(overall: number): 0 | 1 | 2 | 3 | 4 {
  return overall >= 16 ? 4 : overall >= 14 ? 3 : overall >= 12 ? 2 : overall >= 10 ? 1 : 0;
}

export function ExamSessionModal({ enrollmentId, type, open, onClose }: {
  enrollmentId: number; type: SessionType; open: boolean; onClose: () => void;
}) {
  const { t, label } = useI18n();
  const bulletin = useQuery({
    queryKey: ["bulletin", enrollmentId], queryFn: () => api<Bulletin>(`/enrollments/${enrollmentId}/bulletin`), enabled: open,
  });
  return (
    <Modal open={open} onClose={onClose} wide title={`${label("SessionType", type)}`}>
      {open && (bulletin.data
        ? <SessionForm bulletin={bulletin.data} enrollmentId={enrollmentId} type={type} onClose={onClose} />
        : <Spinner label={t("common.loading")} />)}
    </Modal>
  );
}

/** Saisie d'une session ; `inline` l'intègre à la fiche (sans annuler, déjà affiché). */
export function SessionForm({ bulletin, enrollmentId, type, onClose, inline }: { bulletin: Bulletin; enrollmentId: number; type: SessionType; onClose: () => void; inline?: boolean }) {
  const { t, label } = useI18n();
  const toast = useToast();
  const qc = useQueryClient();
  const [formError, setFormError] = useState<string>();
  const existing = bulletin.sessions.find((s) => s.type === type);
  const str = (n?: number | null) => (n != null ? String(n) : "");

  const { register, handleSubmit, control, setError, formState: { errors } } = useForm<Values>({
    defaultValues: {
      examNumber: existing?.examNumber ?? "",
      absent: existing?.absent ?? false,
      modulesAverage: str(existing?.modulesAverage),
      finalExamGrade: str(existing?.finalExamGrade),
      overallAverage: str(existing?.overallAverage),
      passThreshold: String(existing?.passThreshold ?? 10),
    },
  });
  const v = useWatch({ control });
  const preview = previewSession({
    absent: !!v.absent, modulesAverage: v.modulesAverage ?? "", finalExamGrade: v.finalExamGrade ?? "",
    overallAverage: v.overallAverage ?? "", passThreshold: v.passThreshold ?? "",
  });

  const save = useMutation({
    mutationFn: (f: Values) => api(`/enrollments/${enrollmentId}/sessions/${type}`, {
      method: "PUT",
      body: {
        examNumber: f.examNumber || undefined,
        absent: f.absent,
        modulesAverage: !f.absent && isNum(f.modulesAverage) ? Number(f.modulesAverage) : undefined,
        finalExamGrade: !f.absent && isNum(f.finalExamGrade) ? Number(f.finalExamGrade) : undefined,
        overallAverage: !f.absent && isNum(f.overallAverage) ? Number(f.overallAverage) : undefined,
        passThreshold: isNum(f.passThreshold) ? Number(f.passThreshold) : undefined,
      },
    }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["beneficiaries"] });
      qc.invalidateQueries({ queryKey: ["bulletin"] });
      qc.invalidateQueries({ queryKey: ["dashboard"] });
      toast.success(t("ben.exam.saved"));
      onClose();
    },
    onError: (e) => { if (!applyServerErrors(e, setError)) setFormError(errorText(e, t)); },
  });

  const discard = useMutation({
    mutationFn: () => api(`/enrollments/${enrollmentId}/sessions/${type}`, { method: "DELETE" }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["beneficiaries"] });
      qc.invalidateQueries({ queryKey: ["bulletin"] });
      qc.invalidateQueries({ queryKey: ["dashboard"] });
      onClose();
    },
    onError: (e) => setFormError(errorText(e, t)),
  });

  const gradeRule = { validate: (x: string) => x === "" || (Number(x) >= 0 && Number(x) <= 20) || "0 – 20" };
  const absent = !!v.absent;

  return (
    <form onSubmit={handleSubmit((f) => { setFormError(undefined); save.mutate(f); })} className="space-y-4" noValidate>
      {type === "MAKEUP" && <p className="rounded-lg bg-warn-50 px-3 py-2 text-sm text-warn">{t("ben.exam.makeupHint")}</p>}
      <div className="flex flex-wrap items-end gap-4">
        <Field label={t("ben.exam.number")} className="max-w-xs"><Input className="ltr-field" {...register("examNumber")} /></Field>
        <Checkbox label={t("ben.exam.absent")} {...register("absent")} />
      </div>

      <div className="grid gap-4 sm:grid-cols-4">
        <Field label={t("ben.exam.modulesAverage")} error={errors.modulesAverage?.message}>
          <Input type="number" step="0.01" min={0} max={20} className="ltr-field" disabled={absent} invalid={!!errors.modulesAverage} {...register("modulesAverage", gradeRule)} />
        </Field>
        <Field label={t("ben.exam.finalGrade")} error={errors.finalExamGrade?.message}>
          <Input type="number" step="0.01" min={0} max={20} className="ltr-field" disabled={absent} invalid={!!errors.finalExamGrade} {...register("finalExamGrade", gradeRule)} />
        </Field>
        <Field label={t("ben.exam.overall")} error={errors.overallAverage?.message}>
          <Input type="number" step="0.01" min={0} max={20} className="ltr-field" disabled={absent} invalid={!!errors.overallAverage} {...register("overallAverage", gradeRule)} />
        </Field>
        <Field label={t("ben.exam.thresholdLabel")} hint={t("ben.exam.thresholdHint")}>
          <Input type="number" step="0.01" min={0} max={20} className="ltr-field" {...register("passThreshold", gradeRule)} />
        </Field>
      </div>

      <div className="rounded-lg bg-brand-50 px-3 py-2 text-sm">
        <span className="text-muted">{t("ben.exam.resultPreview")} : </span>
        <b>{label("ExamResult", preview.result)}</b>
        {preview.mention > 0 && <> · {t("ben.exam.mention")} : {t(`ben.mention.${preview.mention}` as MessageKey)}</>}
      </div>
      {preview.inconsistent && <p role="status" className="rounded-lg bg-warn-50 px-3 py-2 text-sm text-warn">{t("ben.exam.inconsistent")}</p>}

      {formError && <p role="alert" className="rounded-lg bg-danger-50 px-3 py-2 text-sm text-danger">{formError}</p>}
      <div className="flex justify-end gap-2">
        {existing && (
          <Button variant="secondary" loading={discard.isPending}
            onClick={() => { if (window.confirm(t("common.delete") + " ؟")) discard.mutate(); }}>{t("common.delete")}</Button>
        )}
        {!inline && <Button variant="secondary" onClick={onClose}>{t("common.cancel")}</Button>}
        <Button type="submit" loading={save.isPending}>{t("common.save")}</Button>
      </div>
    </form>
  );
}
