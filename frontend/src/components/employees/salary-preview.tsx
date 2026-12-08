"use client";

import { Field, Input } from "@/components/ui/form";
import { useI18n } from "@/lib/i18n";

/** Taux d'IR appliqué au salaire brut du formateur invité (identique au serveur). */
export const INCOME_TAX_RATE = 0.3;

/** brut = taux horaire × mois par an × heures par mois ; IR = brut × 30 % ; net = brut − IR. */
export function computeSalary(rate: unknown, months: unknown, hours: unknown) {
  const [r, m, h] = [rate, months, hours].map((x) => (x === "" || x == null ? NaN : Number(x)));
  if ([r, m, h].some((x) => Number.isNaN(x))) return null;
  const gross = Math.round(r * m * h * 100) / 100;
  const tax = Math.round(gross * INCOME_TAX_RATE * 100) / 100;
  return { gross, tax, net: Math.round((gross - tax) * 100) / 100 };
}

/** Brut, IR et net calculés en direct (lecture seule) à partir des trois champs saisis. */
export function SalaryPreview({ rate, months, hours }: { rate: unknown; months: unknown; hours: unknown }) {
  const { t, num } = useI18n();
  const s = computeSalary(rate, months, hours);
  const show = (x?: number) => (x == null ? "" : num(x, 2));
  return (
    <div className="grid gap-4 sm:grid-cols-3">
      <Field label={t("hr.guest.gross")}><Input disabled readOnly value={show(s?.gross)} /></Field>
      <Field label={t("hr.guest.tax")}><Input disabled readOnly value={show(s?.tax)} /></Field>
      <Field label={t("hr.guest.net")}><Input disabled readOnly value={show(s?.net)} /></Field>
    </div>
  );
}
