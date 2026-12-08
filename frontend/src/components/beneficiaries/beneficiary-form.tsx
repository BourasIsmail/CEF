"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { Button } from "@/components/ui/button";
import { Field, Input, Select, Textarea } from "@/components/ui/form";
import { OptionField } from "@/components/ui/option-group";
import { NumberedSection, SectionNav } from "@/components/ui/section";
import { useToast } from "@/components/ui/toast";
import { api } from "@/lib/api";
import { COUNTRIES } from "@/lib/countries";
import { errorText } from "@/lib/errors";
import { applyServerErrors } from "@/lib/form";
import { useI18n, type MessageKey } from "@/lib/i18n";
import { useCentersOptions } from "@/lib/queries";
import type { BeneficiaryDetail, StatCategory } from "@/lib/types";

const ID_TYPES = ["NATIONAL_ID", "PASSPORT", "RESIDENCE_CARD", "BIRTH_CERTIFICATE", "OTHER"] as const;
const LEVELS = ["NONE", "PRIMARY", "LOWER_SECONDARY", "UPPER_SECONDARY", "BACCALAUREATE", "UNIVERSITY", "VOCATIONAL", "OTHER"] as const;
const FAMILY = ["SINGLE", "MARRIED", "DIVORCED", "WIDOWED", "OTHER"] as const;
const DISABILITIES = ["MOTOR", "AUDITORY", "VISUAL", "INTELLECTUAL", "MULTIPLE", "OTHER"] as const;
const MIGRATIONS = ["REGULAR", "IRREGULAR", "REFUGEE", "ASYLUM_SEEKER", "OTHER"] as const;
type Cat = "vulnerable" | "disability" | "migrant" | "vulnerableWoman" | "other";

interface Values {
  centerId: string; registrationNumber: string; registrationDate: string; gender: "M" | "F" | "";
  fullNameAr: string; fullNameFr: string; birthDate: string; birthPlace: string;
  idDocumentType: string; idDocumentOtherText: string; idDocumentNumber: string; phone: string; address: string; educationLevel: string; additionalInfo: string;
  familyStatus: string; familyStatusOtherText: string;
  categories: Cat[]; disabilityType: string; disabilityOtherText: string;
  migrationStatus: string; migrationOtherText: string; originCountry: string; originCountryOtherText: string; otherCategoryText: string;
}

const today = () => new Date().toISOString().slice(0, 10);

function initial(b: BeneficiaryDetail | undefined): Values {
  const categories: Cat[] = [];
  if (b?.vulnerable) categories.push("vulnerable");
  if (b?.disabilityType) categories.push("disability");
  if (b?.migrationStatus) categories.push("migrant");
  if (b?.vulnerableWoman) categories.push("vulnerableWoman");
  if (b?.otherCategoryText) categories.push("other");
  return {
    centerId: b ? String(b.centerId) : "", registrationNumber: b?.registrationNumber ?? "", registrationDate: b?.registrationDate ?? today(),
    gender: b?.gender ?? "", fullNameAr: b?.fullNameAr ?? "", fullNameFr: b?.fullNameFr ?? "", birthDate: b?.birthDate ?? "", birthPlace: b?.birthPlace ?? "",
    idDocumentType: b?.idDocumentType ?? "", idDocumentOtherText: b?.idDocumentOtherText ?? "", idDocumentNumber: b?.idDocumentNumber ?? "", phone: b?.phone ?? "", address: b?.address ?? "",
    educationLevel: b?.educationLevel ?? "", additionalInfo: b?.additionalInfo ?? "",
    familyStatus: b?.familyStatus ?? "", familyStatusOtherText: b?.familyStatusOtherText ?? "",
    categories, disabilityType: b?.disabilityType ?? "", disabilityOtherText: b?.disabilityOtherText ?? "",
    migrationStatus: b?.migrationStatus ?? "", migrationOtherText: b?.migrationOtherText ?? "", originCountry: b?.originCountry ?? "", originCountryOtherText: b?.originCountryOtherText ?? "", otherCategoryText: b?.otherCategoryText ?? "",
  };
}

function ageOf(birth: string): number | null {
  if (!birth) return null;
  const d = new Date(birth);
  if (Number.isNaN(d.getTime())) return null;
  const now = new Date();
  let age = now.getFullYear() - d.getFullYear();
  if (now.getMonth() < d.getMonth() || (now.getMonth() === d.getMonth() && now.getDate() < d.getDate())) age--;
  return age >= 0 ? age : null;
}

/** Même règle de priorité que le serveur : migrant > handicap > autre > reste. */
function categoryOf(c: Cat[]): StatCategory {
  if (c.includes("migrant")) return "MIGRANT";
  if (c.includes("disability")) return "DISABLED";
  if (c.includes("vulnerableWoman")) return "OTHER";
  return "REMAINING";
}

/**
 * Fiche d'un bénéficiaire, dans l'ordre des maquettes : 1 données personnelles (situation familiale en dernier),
 * 2 situation sociale à choix multiple, 3 formation, 4 résultats de fin de formation, 5 diplôme.
 */
export function BeneficiaryForm({ beneficiary }: { beneficiary?: BeneficiaryDetail }) {
  const { t, name, label, num, locale } = useI18n();
  const router = useRouter();
  const toast = useToast();
  const qc = useQueryClient();
  const [formError, setFormError] = useState<string>();
  const centers = useCentersOptions();

  const { register, handleSubmit, control, setError, formState: { errors } } =
    useForm<Values>({ defaultValues: initial(beneficiary) });
  const v = useWatch({ control });
  const cats = (v.categories ?? []) as Cat[];
  const centerId = v.centerId ?? "";

  const age = ageOf(v.birthDate ?? "");

  const save = useMutation({
    mutationFn: async (f: Values) => {
      const c = f.categories as Cat[];
      const dis = c.includes("disability");
      const mig = c.includes("migrant");
      const body = {
        centerId: Number(f.centerId), registrationNumber: f.registrationNumber || undefined, registrationDate: f.registrationDate, gender: f.gender,
        fullNameAr: f.fullNameAr, fullNameFr: f.fullNameFr || undefined, birthDate: f.birthDate, birthPlace: f.birthPlace || undefined,
        idDocumentType: f.idDocumentType || undefined, idDocumentOtherText: f.idDocumentType === "OTHER" ? f.idDocumentOtherText : undefined, idDocumentNumber: f.idDocumentNumber || undefined,
        address: f.address || undefined, phone: f.phone || undefined, educationLevel: f.educationLevel || undefined,
        familyStatus: f.familyStatus || undefined, familyStatusOtherText: f.familyStatus === "OTHER" ? f.familyStatusOtherText : undefined,
        additionalInfo: f.additionalInfo || undefined,
        vulnerable: c.includes("vulnerable"),
        disabilityType: dis ? f.disabilityType || undefined : undefined,
        disabilityOtherText: dis && f.disabilityType === "OTHER" ? f.disabilityOtherText : undefined,
        migrationStatus: mig ? f.migrationStatus || undefined : undefined,
        migrationOtherText: mig && f.migrationStatus === "OTHER" ? f.migrationOtherText : undefined,
        originCountry: mig ? f.originCountry || undefined : undefined,
        originCountryOtherText: mig && f.originCountry === "OTHER" ? f.originCountryOtherText : undefined,
        otherCategoryText: c.includes("other") ? f.otherCategoryText : undefined,
        vulnerableWoman: c.includes("vulnerableWoman"),
      };
      const saved = beneficiary
        ? await api<BeneficiaryDetail>(`/beneficiaries/${beneficiary.id}`, { method: "PUT", body })
        : await api<BeneficiaryDetail>("/beneficiaries", { method: "POST", body });
      return saved;
    },
    onSuccess: (b) => {
      qc.invalidateQueries({ queryKey: ["beneficiaries"] });
      qc.invalidateQueries({ queryKey: ["centers"] });
      qc.invalidateQueries({ queryKey: ["bulletin"] });
      toast.success(t(beneficiary ? "ben.updated" : "ben.created"));
      router.push(`/beneficiaries/${b.id}`);
    },
    onError: (e) => {
      if (!applyServerErrors(e, setError)) setFormError(errorText(e, t));
      window.scrollTo({ top: 0, behavior: "smooth" });
    },
  });

  const required = { required: t("common.required") };
  const err = (k: keyof Values) => errors[k]?.message as string | undefined;
  const sections = [{ id: "p1", title: t("ben.section.personal") }, { id: "p2", title: t("ben.section.social") }];
  const countryOptions = COUNTRIES.some((c) => c.code === v.originCountry) || !v.originCountry ? COUNTRIES : [{ code: v.originCountry, ar: v.originCountry, fr: v.originCountry }, ...COUNTRIES];

  return (
    <form onSubmit={handleSubmit((f) => { setFormError(undefined); save.mutate(f); })} noValidate className="space-y-6">
      {formError && <p role="alert" className="rounded-lg bg-danger-50 px-4 py-3 text-sm text-danger">{formError}</p>}
      <SectionNav sections={sections} />

      <NumberedSection id="p1" num={1} title={sections[0].title}>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-12">
          <Field className="lg:col-span-3" label={t("ben.field.center")} required error={err("centerId")}>
            <Select disabled={!!beneficiary} invalid={!!errors.centerId} {...register("centerId", required)}>
              <option value="">{t("common.select")}</option>
              {beneficiary && <option value={beneficiary.centerId}>{beneficiary.centerNameAr}</option>}
              {centers.data?.filter((c) => c.id !== beneficiary?.centerId).map((c) => <option key={c.id} value={c.id}>{name(c)}</option>)}
            </Select>
          </Field>
          <Field className="sm:col-span-1 lg:col-span-3" label={t("ben.field.reg")} hint={beneficiary ? undefined : t("ben.field.regHint")} error={err("registrationNumber")}><Input className="ltr-field" {...register("registrationNumber")} /></Field>
          <Field className="sm:col-span-1 lg:col-span-3" label={t("ben.field.regDate")} required error={err("registrationDate")}><Input type="date" className="ltr-field" invalid={!!errors.registrationDate} {...register("registrationDate", required)} /></Field>
          <Field className="sm:col-span-1 lg:col-span-3" label={t("ben.field.gender")} required error={err("gender")}>
            <Select invalid={!!errors.gender} {...register("gender", required)}>
              <option value="">{t("common.select")}</option>
              <option value="F">{label("Gender", "F")}</option>
              <option value="M">{label("Gender", "M")}</option>
            </Select>
          </Field>
          <Field className="lg:col-span-4" label={t("ben.field.nameAr")} required error={err("fullNameAr")}><Input invalid={!!errors.fullNameAr} {...register("fullNameAr", required)} /></Field>
          <Field className="lg:col-span-4" label={t("ben.field.nameFr")} error={err("fullNameFr")}><Input className="ltr-field" {...register("fullNameFr")} /></Field>
          <Field className="lg:col-span-2" label={t("ben.field.birthDate")} required error={err("birthDate")}><Input type="date" className="ltr-field" invalid={!!errors.birthDate} {...register("birthDate", required)} /></Field>
          <Field className="lg:col-span-2" label={t("ben.field.age")}><Input disabled readOnly value={age == null ? "" : num(age)} /></Field>
          <Field className="lg:col-span-3" label={t("ben.field.birthPlace")}><Input {...register("birthPlace")} /></Field>
          <Field className="lg:col-span-3" label={t("ben.field.idType")}>
            <Select {...register("idDocumentType")}>
              <option value="">{t("common.select")}</option>
              {ID_TYPES.map((x) => <option key={x} value={x}>{label("IdDocumentType", x)}</option>)}
            </Select>
          </Field>
          {v.idDocumentType === "OTHER" && (
            <Field className="lg:col-span-3" label={t("ben.field.idOther")} required error={err("idDocumentOtherText")}>
              <Input invalid={!!errors.idDocumentOtherText} placeholder={t("ben.field.specify")}
                {...register("idDocumentOtherText", { validate: (x) => v.idDocumentType !== "OTHER" || !!x.trim() || t("common.required") })} />
            </Field>
          )}
          <Field className="lg:col-span-3" label={t("ben.field.idNumber")}><Input className="ltr-field" {...register("idDocumentNumber")} /></Field>
          <Field className="lg:col-span-3" label={t("ben.field.phone")}><Input type="tel" className="ltr-field" {...register("phone")} /></Field>
          <Field label={t("ben.field.address")} className="lg:col-span-8"><Input {...register("address")} /></Field>
          <Field className="lg:col-span-4" label={t("ben.field.education")}>
            <Select {...register("educationLevel")}>
              <option value="">{t("common.select")}</option>
              {LEVELS.map((x) => <option key={x} value={x}>{label("EducationLevel", x)}</option>)}
            </Select>
          </Field>
          <Field label={t("ben.field.info")} className="sm:col-span-2 lg:col-span-12"><Textarea {...register("additionalInfo")} /></Field>
        </div>
        <OptionField control={control} name="familyStatus" legend={t("ben.legend.family")}
          options={FAMILY.map((x) => ({ value: x, label: x === "OTHER" ? t("ben.family.other") : label("FamilyStatus", x) }))} />
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label={t("ben.field.familyOther")} required={v.familyStatus === "OTHER"} error={err("familyStatusOtherText")}>
            <Input disabled={v.familyStatus !== "OTHER"} invalid={!!errors.familyStatusOtherText}
              {...register("familyStatusOtherText", { validate: (x) => v.familyStatus !== "OTHER" || !!x.trim() || t("common.required") })} />
          </Field>
        </div>
      </NumberedSection>

      <NumberedSection id="p2" num={2} title={sections[1].title} tone="info"
        banner={t("ben.banner.social", { category: t(`category.${categoryOf(cats)}` as MessageKey) })}>
        <OptionField control={control} name="categories" multiple legend={t("ben.cat.legend")}
          options={[
            { value: "vulnerable", label: t("ben.cat.vulnerable") }, { value: "disability", label: t("ben.cat.disability") },
            { value: "migrant", label: t("ben.cat.migrant") }, { value: "vulnerableWoman", label: t("ben.cat.vulnerableWoman") },
            {
              value: "other", label: t("ben.cat.other"),
              extra: cats.includes("other") ? (
                <Input className="w-48" aria-label={t("ben.cat.other")} placeholder={t("ben.field.specify")} invalid={!!errors.otherCategoryText}
                  {...register("otherCategoryText", { validate: (y) => !cats.includes("other") || !!y.trim() || t("common.required") })} />
              ) : undefined,
            },
          ]} />
        <OptionField control={control} name="disabilityType" legend={t("ben.legend.disability")} disabled={!cats.includes("disability")}
          options={DISABILITIES.map((x) => ({
            value: x, label: label("DisabilityType", x),
            extra: x === "OTHER" && cats.includes("disability") ? (
              <Input className="w-48" aria-label={t("ben.field.disabilityOther")} placeholder={t("ben.field.specify")} invalid={!!errors.disabilityOtherText}
                {...register("disabilityOtherText", { validate: (y) => !(cats.includes("disability") && v.disabilityType === "OTHER") || !!y.trim() || t("common.required") })} />
            ) : undefined,
          }))} />
        <OptionField control={control} name="migrationStatus" legend={t("ben.legend.migration")} disabled={!cats.includes("migrant")}
          options={MIGRATIONS.map((x) => ({
            value: x, label: label("MigrationStatus", x),
            extra: x === "OTHER" && cats.includes("migrant") ? (
              <Input className="w-48" aria-label={t("ben.field.migrationOther")} placeholder={t("ben.field.specify")} invalid={!!errors.migrationOtherText}
                {...register("migrationOtherText", { validate: (y) => !(cats.includes("migrant") && v.migrationStatus === "OTHER") || !!y.trim() || t("common.required") })} />
            ) : undefined,
          }))} />
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Field label={t("ben.field.origin")}>
            <Select disabled={!cats.includes("migrant")} {...register("originCountry")}>
              <option value="">{t("common.select")}</option>
              {countryOptions.map((c) => <option key={c.code} value={c.code}>{locale === "ar" ? c.ar : c.fr}</option>)}
              <option value="OTHER">{t("ben.origin.other")}</option>
            </Select>
          </Field>
          {cats.includes("migrant") && v.originCountry === "OTHER" && (
            <Field label={t("ben.field.originOther")} required error={err("originCountryOtherText")}>
              <Input invalid={!!errors.originCountryOtherText} placeholder={t("ben.field.specify")}
                {...register("originCountryOtherText", { validate: (x) => v.originCountry !== "OTHER" || !!x.trim() || t("common.required") })} />
            </Field>
          )}
        </div>
      </NumberedSection>

      <div className="flex justify-start gap-3 pt-2">
        <Button type="submit" loading={save.isPending} className="min-h-12 px-7">{beneficiary ? t("ben.saveChanges") : t("common.save")}</Button>
        <Button variant="secondary" className="min-h-12 px-6" onClick={() => router.back()}>{t("common.cancel")}</Button>
      </div>

    </form>
  );
}
