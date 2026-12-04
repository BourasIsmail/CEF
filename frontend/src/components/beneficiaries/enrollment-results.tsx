"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { SessionForm } from "./exam-session-modal";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/form";
import { Spinner } from "@/components/ui/states";
import { useToast } from "@/components/ui/toast";
import { api } from "@/lib/api";
import { errorText } from "@/lib/errors";
import { useI18n } from "@/lib/i18n";
import type { Bulletin, DiplomaView, EnrollmentView, SessionType, SessionView } from "@/lib/types";

const card = "rounded-xl border border-line bg-white p-6 space-y-3.5";

/** Résultats d'examen de la dernière inscription et diplôme, tels que dans la maquette « fiche bénéficiaire ». */
export function EnrollmentResults({ enrollment, writer }: { enrollment: EnrollmentView; writer: boolean }) {
  const { t, label, num } = useI18n();
  const bulletin = useQuery({ queryKey: ["bulletin", enrollment.id], queryFn: () => api<Bulletin>(`/enrollments/${enrollment.id}/bulletin`) });
  if (bulletin.isPending) return <Spinner />;
  if (bulletin.isError) return null;
  const b = bulletin.data;
  const sessions = [...b.sessions].sort((x) => (x.type === "NORMAL" ? -1 : 1));
  const threshold = sessions[0]?.passThreshold ?? 10;
  const canEnter = writer && enrollment.status !== "DEPARTED";
  const canMakeup = canEnter && b.makeupAllowed;
  const note = (v?: number | null) => (v != null ? num(v, 2) : "—");

  const resultText = (s: SessionView) => s.result === "PASSED" ? t("ben.res.passed")
    : s.result === "FAILED" ? t(s.type === "NORMAL" && b.makeupAllowed ? "ben.res.failedMakeup" : "ben.res.failed")
    : label("ExamResult", s.result);
  const resultTone = (s: SessionView) => s.result === "PASSED" ? "bg-ok-50 text-ok" : s.result === "FAILED" ? "bg-danger-50 text-danger" : "bg-surface text-muted";

  return (
    <>
      <section className={`${card} flex flex-wrap items-center justify-between gap-4 !space-y-0`}>
        <div className="min-w-72 flex-1 text-sm leading-8 text-muted">
          <strong className="text-base text-ink">{t("ben.exam.rule")}</strong><br />
          {t("ben.exam.ruleText")}
        </div>
        <div className="flex flex-col gap-1.5 text-sm font-medium">
          <span>{t("ben.exam.thresholdLabel")}</span>
          <Input readOnly className="ltr-field w-28 text-center" value={num(threshold, 2)} aria-label={t("ben.exam.thresholdLabel")} />
        </div>
      </section>

      {sessions.map((s) => {
        return (
          <section key={s.type} className={card}>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-xl font-semibold">{label("SessionType", s.type)}</h2>
              <span className={`rounded-full px-3.5 py-1.5 text-sm font-semibold ${resultTone(s)}`}>{resultText(s)}</span>
            </div>
            {(s.type === "NORMAL" ? canEnter : canMakeup) ? (
              <SessionForm key={JSON.stringify(s)} bulletin={b} enrollmentId={enrollment.id} type={s.type} inline onClose={() => {}} />
            ) : (
            <dl className="grid gap-3 text-sm sm:grid-cols-4">
              {s.absent && <div className="sm:col-span-4 font-semibold text-muted">{label("ExamResult", "ABSENT")}</div>}
              {([
                ["ben.exam.modulesAverage", note(s.modulesAverage)],
                ["ben.exam.finalGrade", note(s.finalExamGrade)],
                ["ben.exam.overall", note(s.overallAverage)],
                ["ben.exam.mention", s.mention ?? "—"],
              ] as const).map(([k, val]) => (
                <div key={k} className="rounded-lg bg-surface p-3"><dt className="text-muted">{t(k)}</dt><dd className="mt-1 text-lg font-bold tabular-nums">{val}</dd></div>
              ))}
            </dl>
            )}
          </section>
        );
      })}
      {canMakeup && sessions.length > 0 && !sessions.some((x) => x.type === "MAKEUP") && (
        <section className={card}>
          <h2 className="text-xl font-semibold">{label("SessionType", "MAKEUP")}</h2>
          <SessionForm bulletin={b} enrollmentId={enrollment.id} type="MAKEUP" inline onClose={() => {}} />
        </section>
      )}
      {sessions.length === 0 && (
        <section className={card}>
          <p className="text-sm text-muted">{t("ben.exam.noSession")}</p>
          {canEnter && <SessionForm bulletin={b} enrollmentId={enrollment.id} type="NORMAL" inline onClose={() => {}} />}
        </section>
      )}

      <DiplomaCard key={`${enrollment.id}-${enrollment.diploma?.serialNumber ?? ""}`} enrollment={enrollment} writer={writer} />

    </>
  );
}

interface DiplomaValues { receivedDate: string; serialNumber: string; additionalInfo: string }

function DiplomaCard({ enrollment, writer }: { enrollment: EnrollmentView; writer: boolean }) {
  const { t } = useI18n();
  const toast = useToast();
  const qc = useQueryClient();
  const d: DiplomaView | undefined = enrollment.diploma;
  const open = enrollment.status === "GRADUATED" && writer;
  const { register, handleSubmit, formState: { errors } } = useForm<DiplomaValues>({
    defaultValues: { receivedDate: d?.receivedDate ?? "", serialNumber: d?.serialNumber ?? "", additionalInfo: d?.additionalInfo ?? "" },
  });
  const save = useMutation({
    mutationFn: (v: DiplomaValues) =>
      api(`/enrollments/${enrollment.id}/diploma`, { method: "PUT", body: { serialNumber: v.serialNumber, receivedDate: v.receivedDate || undefined, additionalInfo: v.additionalInfo || undefined } }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["beneficiaries"] });
      qc.invalidateQueries({ queryKey: ["bulletin"] });
      toast.success(t("ben.saved"));
    },
    onError: (e) => toast.error(errorText(e, t)),
  });
  return (
    <section className={card}>
      <h2 className="text-xl font-semibold">{t("ben.diploma.title")}</h2>
      {enrollment.status !== "GRADUATED" && <p className="rounded-lg bg-surface px-3 py-2 text-sm text-muted">{t("ben.banner.diploma")}</p>}
      <form onSubmit={handleSubmit((v) => save.mutate(v))} className="space-y-4" noValidate>
        <fieldset disabled={!open} className="grid gap-4 sm:grid-cols-4">
          <Field label={t("ben.diploma.received")}><Input type="date" className="ltr-field" {...register("receivedDate")} /></Field>
          <Field label={t("ben.diploma.serial")} required error={errors.serialNumber?.message}>
            <Input className="ltr-field" invalid={!!errors.serialNumber} {...register("serialNumber", { required: t("common.required") })} />
          </Field>
          <div className="sm:col-span-2"><Field label={t("ben.diploma.info")}><Input {...register("additionalInfo")} /></Field></div>
        </fieldset>
        {open && <Button type="submit" loading={save.isPending}>{t("common.save")}</Button>}
      </form>
    </section>
  );
}
