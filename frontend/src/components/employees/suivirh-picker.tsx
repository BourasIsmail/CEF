"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect, useMemo, useState } from "react";
import { Search } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input, Select } from "@/components/ui/form";
import { Spinner } from "@/components/ui/states";
import { useToast } from "@/components/ui/toast";
import { api } from "@/lib/api";
import { errorText } from "@/lib/errors";
import { useI18n } from "@/lib/i18n";

interface SrhProvince { id: number; symbols?: string; nameAr?: string; nameFr?: string; coordinationNameAr?: string; coordinationNameFr?: string }
interface SrhPerson { ppr: number; matricule: string; nameAr?: string; nameFr?: string; gradeAr?: string; gradeFr?: string; echelle?: number; alreadyImported: boolean }
interface ImportResult { created: number; skipped: string[] }

/** Normalisation pour rapprocher une province CEF d'une province SUIVI RH par son nom. */
const norm = (s?: string | null) =>
  (s ?? "").toLowerCase().normalize("NFD").replace(/[ً-ٟ̀-ͯ]/g, "").replace(/[أإآ]/g, "ا").replace(/ة/g, "ه")
    .replace(/\b(province|prefecture|delegation|direction|provinciale|de|d|du|la|le|l|al|el)\b/g, " ").replace(/(عمالة|اقليم|مديرية|المديرية|الاقليمية|مندوبية|إقليم|و)/g, " ").replace(/[^\p{L}\p{N}]+/gu, " ").trim();

/**
 * Personnel de l'Entraide Nationale issu de SUIVI RH : liste filtrée par province, cases à cocher, sexe à renseigner,
 * puis un agent est créé par personne cochée dans le centre choisi. N'apparaît que si l'accès SUIVI RH est configuré.
 */
export function SuiviRhPicker({ centerId, employeeType, provinceName }: { centerId: string; employeeType: string; provinceName?: string }) {
  const { t, locale } = useI18n();
  const router = useRouter();
  const toast = useToast();
  const qc = useQueryClient();
  const [chosenProvince, setProvinceId] = useState("");
  const [q, setQ] = useState("");
  const [picked, setPicked] = useState<Record<number, string>>({}); // ppr -> sexe ("" = pas encore choisi)

  const status = useQuery({ queryKey: ["suivirh", "status"], queryFn: () => api<{ configured: boolean }>("/suivi-rh/status"), staleTime: 5 * 60_000 });
  const provinces = useQuery({
    queryKey: ["suivirh", "provinces"], enabled: status.data?.configured === true,
    queryFn: () => api<SrhProvince[]>("/suivi-rh/provinces"), staleTime: 5 * 60_000, retry: false,
  });

  // province SUIVI RH préremplie d'après le nom de la province du centre / du compte (modifiable)
  const auto = useMemo(() => {
    const target = norm(provinceName);
    if (!provinces.data || !target) return "";
    const hit = provinces.data.find((p) => [p.nameAr, p.nameFr].some((n) => { const x = norm(n); return x && (x === target || x.includes(target) || target.includes(x)); }));
    return hit ? String(hit.id) : "";
  }, [provinces.data, provinceName]);

  const provinceId = chosenProvince || auto;
  const persons = useQuery({
    queryKey: ["suivirh", "persons", provinceId], enabled: !!provinceId,
    queryFn: () => api<SrhPerson[]>("/suivi-rh/persons", { query: { provinceId } }), retry: false,
  });

  const needle = norm(q);
  const shown = useMemo(
    () => (persons.data ?? []).filter((p) => !needle || norm(`${p.nameAr ?? ""} ${p.nameFr ?? ""}`).includes(needle) || (p.matricule ?? "").toLowerCase().includes(q.trim().toLowerCase())),
    [persons.data, needle, q],
  );
  const selectable = shown.filter((p) => !p.alreadyImported);
  const checked = Object.keys(picked).map(Number);
  const incomplete = checked.some((id) => !picked[id]);
  const ready = !!centerId && !!employeeType && checked.length > 0 && !incomplete;

  const toggle = (ppr: number) => setPicked((s) => { const n = { ...s }; if (ppr in n) delete n[ppr]; else n[ppr] = ""; return n; });
  const allOn = selectable.length > 0 && selectable.every((p) => p.ppr in picked);
  const toggleAll = () => setPicked((s) => {
    const n = { ...s };
    selectable.forEach((p) => { if (allOn) delete n[p.ppr]; else if (!(p.ppr in n)) n[p.ppr] = ""; });
    return n;
  });

  const run = useMutation({
    mutationFn: () => api<ImportResult>("/suivi-rh/import", {
      method: "POST",
      body: { centerId: Number(centerId), employeeType, suiviRhProvinceId: Number(provinceId), persons: checked.map((ppr) => ({ ppr, gender: picked[ppr] })) },
    }),
    onSuccess: (r) => {
      qc.invalidateQueries({ queryKey: ["employees"] });
      qc.invalidateQueries({ queryKey: ["suivirh", "persons"] });
      qc.invalidateQueries({ queryKey: ["centers"] });
      toast.success(t("hr.srh.done", { n: r.created, skipped: r.skipped.length }));
      router.push(`/employees?centerId=${centerId}`);
    },
    onError: (e) => toast.error(errorText(e, t)),
  });

  if (status.isPending || status.data?.configured !== true) return null;
  const nameOf = (x: { nameAr?: string; nameFr?: string }) => (locale === "fr" ? x.nameFr || x.nameAr : x.nameAr || x.nameFr) ?? "";

  return (
    <section className="space-y-4 rounded-xl border border-brand-200 bg-brand-50/40 p-5" aria-labelledby="srh-title">
      <div>
        <h2 id="srh-title" className="text-lg font-bold">{t("hr.srh.title")}</h2>
        <p className="mt-1 text-sm text-muted">{t("hr.srh.hint")}</p>
      </div>
      {provinces.isError ? <p role="alert" className="text-sm text-danger">{errorText(provinces.error, t)}</p> : (
        <div className="grid gap-3 sm:grid-cols-2">
          <label className="block text-[13px] font-medium">{t("hr.srh.province")}
            <Select className="mt-1" value={provinceId} onChange={(e) => { setProvinceId(e.target.value); setPicked({}); }}>
              <option value="">{t("common.select")}</option>
              {provinces.data?.map((p) => <option key={p.id} value={p.id}>{nameOf(p)}{p.coordinationNameFr || p.coordinationNameAr ? ` — ${locale === "fr" ? p.coordinationNameFr || p.coordinationNameAr : p.coordinationNameAr || p.coordinationNameFr}` : ""}</option>)}
            </Select>
          </label>
          <label className="relative block text-[13px] font-medium">{t("common.search")}
            <Search className="pointer-events-none absolute bottom-2.5 start-3 size-4 text-muted" aria-hidden />
            <Input className="mt-1 ps-9" value={q} onChange={(e) => setQ(e.target.value)} placeholder={t("hr.srh.search")} />
          </label>
        </div>
      )}
      {persons.isPending && provinceId && <Spinner />}
      {persons.isError && <p role="alert" className="text-sm text-danger">{errorText(persons.error, t)}</p>}
      {persons.data && (
        <>
          <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
            <span className="text-muted">{t("hr.srh.count", { shown: shown.length, total: persons.data.length })}</span>
            <button type="button" className="font-semibold text-brand-700 hover:underline disabled:opacity-50" disabled={selectable.length === 0} onClick={toggleAll}>
              {allOn ? t("hr.srh.clearAll") : t("hr.srh.selectAll")}
            </button>
          </div>
          <div className="max-h-96 overflow-y-auto rounded-lg border border-line bg-white">
            {shown.length === 0 && <p className="p-4 text-sm text-muted">{t("hr.srh.none")}</p>}
            {shown.map((p) => {
              const on = p.ppr in picked;
              return (
                <div key={p.ppr} className={`flex flex-wrap items-center gap-3 border-b border-line px-3 py-2.5 last:border-0 ${p.alreadyImported ? "bg-surface opacity-60" : ""}`}>
                  <input type="checkbox" className="size-4 accent-brand-600" checked={on} disabled={p.alreadyImported} onChange={() => toggle(p.ppr)} aria-label={nameOf(p)} />
                  <div className="min-w-0 flex-[1_1_16rem]">
                    <div className="text-sm font-semibold">{p.nameAr || p.nameFr}</div>
                    <div className="text-xs text-muted">
                      {p.nameAr && p.nameFr && <span className="ltr-field inline-block">{p.nameFr}</span>}
                      {" · "}<span className="ltr-field inline-block">{p.matricule}</span>
                      {(p.gradeAr || p.gradeFr) && <> · {locale === "fr" ? p.gradeFr || p.gradeAr : p.gradeAr || p.gradeFr}</>}
                    </div>
                  </div>
                  {p.alreadyImported
                    ? <span className="text-xs font-semibold text-muted">{t("hr.srh.imported")}</span>
                    : (
                      <Select className="!w-32 shrink-0" disabled={!on} value={picked[p.ppr] ?? ""} aria-label={t("hr.field.gender")} invalid={on && !picked[p.ppr]}
                        onChange={(e) => setPicked((s) => ({ ...s, [p.ppr]: e.target.value }))}>
                        <option value="">{t("hr.field.gender")}</option>
                        <option value="F">{t("enum.Gender.F")}</option>
                        <option value="M">{t("enum.Gender.M")}</option>
                      </Select>
                    )}
                </div>
              );
            })}
          </div>
          {(!centerId || !employeeType) && <p className="text-sm text-warn">{t("hr.srh.needCenter")}</p>}
          {incomplete && <p className="text-sm text-warn">{t("hr.srh.needGender")}</p>}
          <div className="flex flex-wrap items-center gap-3">
            <Button type="button" disabled={!ready} loading={run.isPending} onClick={() => run.mutate()}>{t("hr.srh.add", { n: checked.length })}</Button>
            <span className="text-sm text-muted">{t("hr.srh.orManual")}</span>
          </div>
        </>
      )}
    </section>
  );
}
