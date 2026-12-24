import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { ApiError } from "./api";

/** Reporte les erreurs de validation du serveur sur les champs du formulaire. Renvoie true s'il y en avait. */
export function applyServerErrors<T extends FieldValues>(e: unknown, setError: UseFormSetError<T>): boolean {
  if (e instanceof ApiError && e.errors) {
    for (const [field, message] of Object.entries(e.errors)) {
      setError(field as Path<T>, { type: "server", message });
    }
    return Object.keys(e.errors).length > 0;
  }
  return false;
}

/** Règle de composition (le serveur vérifie aussi les mots courants, suites, e-mail et province). */
export function passwordComplies(p: string): boolean {
  return p.length >= 12 && p.length <= 72 && /[a-z]/.test(p) && /[A-Z]/.test(p) && /\d/.test(p) && /[^A-Za-z0-9]/.test(p);
}

/** Robustesse indicative d'un mot de passe (0 à 4) : longueur, casse, chiffre, caractère spécial. */
export function passwordStrength(p: string): number {
  if (p.length === 0) return 0;
  return [p.length >= 12, /[a-z]/.test(p) && /[A-Z]/.test(p), /\d/.test(p), /[^A-Za-z0-9]/.test(p)].filter(Boolean).length;
}
