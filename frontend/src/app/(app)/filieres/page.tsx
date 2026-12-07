"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { FiliereEditor } from "@/components/filieres/filiere-panel";
import { FiliereFormModal } from "@/components/filieres/filiere-form-modal";
import { Search } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input, Select } from "@/components/ui/form";
import { PageHeader } from "@/components/ui/card";
import { ErrorState, Spinner } from "@/components/ui/states";
import { api } from "@/lib/api";
import { useMe } from "@/lib/auth";
import { useI18n } from "@/lib/i18n";
import { can } from "@/lib/permissions";
import type { FiliereSummary, PageResponse } from "@/lib/types";

export default function FilieresPage() {
  return (
    <Suspense fallback={<Spinner />}>
      <Workspace />
    </Suspense>
  );
}

/** Écran maître / détail de la maquette : liste des filières à gauche, données et centres à droite. */
function Workspace() {
  const me = useMe();
  const router = useRouter();
  const params = useSearchParams();
  const { t, name, num } = useI18n();
  const admin = can.admin(me);
  const [creating, setCreating] = useState(false);
  const [q, setQ] = useState("");
  const [state, setState] = useState<"" | "active" | "inactive">("");

  const list = useQuery({
    queryKey: ["filieres", "list", "all"],
    queryFn: () => api<PageResponse<FiliereSummary>>("/filieres", { query: { size: 100, sort: "code,asc" } }).then((p) => p.content),
  });

  if (list.isPending) return <Spinner />;
  if (list.isError) return <ErrorState error={list.error} />;

  const filieres = list.data;
  const wanted = Number(params.get("id"));
  const selected = filieres.find((f) => f.id === wanted) ?? filieres[0];
  const needle = q.trim().toLowerCase();
  const shown = filieres.filter((f) =>
    (state === "" || (state === "active") === f.active) &&
    (needle === "" || `${f.nameAr} ${f.nameFr} ${f.code}`.toLowerCase().includes(needle)));
  const programs = new Set(filieres.map((f) => f.programCode));

  return (
    <>
      <PageHeader title={t("filieres.title")} subtitle={t("filieres.subtitle.program", { program: [...programs].join(" / ") || "CEF" })} />
      <div className="flex flex-wrap items-start gap-4">
        <section className="flex min-w-0 flex-[1_1_17.5rem] flex-col gap-2.5 rounded-xl border border-line bg-white p-4">
          <div className="flex items-center justify-between gap-2 px-1">
            <h2 className="text-[17px] font-bold">{t("filieres.list")}</h2>
            {admin && <Button variant="secondary" onClick={() => setCreating(true)}>+ {t("filieres.add")}</Button>}
          </div>
          <div className="flex gap-2">
            <div className="relative min-w-0 flex-1">
              <Search className="pointer-events-none absolute inset-y-0 start-3 my-auto size-4 text-muted" aria-hidden />
              <Input className="ps-9" value={q} onChange={(e) => setQ(e.target.value)} placeholder={t("common.search")} aria-label={t("common.search")} />
            </div>
            <Select className="w-28 shrink-0" value={state} onChange={(e) => setState(e.target.value as "" | "active" | "inactive")} aria-label={t("common.status")}>
              <option value="">{t("common.all")}</option>
              <option value="active">{t("common.active")}</option>
              <option value="inactive">{t("common.inactive")}</option>
            </Select>
          </div>
          <p className="px-1 text-xs text-muted">{num(shown.length)} / {num(filieres.length)}</p>
          <div className="flex max-h-[calc(100vh-18rem)] min-h-40 flex-col gap-2 overflow-y-auto pe-1">
            {shown.map((f) => {
              const on = f.id === selected?.id;
              return (
                <Link key={f.id} href={`/filieres?id=${f.id}`} scroll={false}
                  className={`flex flex-col gap-0.5 rounded-lg border px-3 py-2 ${on ? "border-brand-600 bg-brand-50" : "border-line bg-white hover:bg-brand-50/50"} ${f.active ? "" : "opacity-60"}`}>
                  <span className="text-sm font-semibold">{name(f)}</span>
                  <span className="text-xs text-muted">
                    {t("filieres.meta", { months: t("filieres.months", { n: f.durationMonths }), centers: num(f.centersCount) })}
                  </span>
                </Link>
              );
            })}
            {shown.length === 0 && filieres.length > 0 && <p className="px-1 text-sm text-muted">—</p>}
          </div>
          {filieres.length === 0 && <p className="px-1 text-sm text-muted">{t("filieres.pick")}</p>}
        </section>

        <div className="min-w-0 flex-[3_1_32.5rem]">
          {selected ? <FiliereEditor id={selected.id} admin={admin} /> : null}
        </div>
      </div>
      <FiliereFormModal filiere={null} open={creating} onClose={() => setCreating(false)} onSaved={(id) => router.push(`/filieres?id=${id}`)} />
    </>
  );
}
