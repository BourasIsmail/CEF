"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Modal } from "@/components/ui/modal";
import { useToast } from "@/components/ui/toast";
import { api } from "@/lib/api";
import { errorText } from "@/lib/errors";
import { useT } from "@/lib/i18n";
import type { UserView } from "@/lib/types";

/** Réinitialisation par l'administrateur : le compte reprend le mot de passe par défaut et doit le changer. */
export function ResetPasswordModal({ user, onClose }: { user: UserView | null; onClose: () => void }) {
  const t = useT();
  return (
    <Modal open={!!user} onClose={onClose} title={`${t("users.resetPassword.title")} — ${user?.fullName ?? ""}`}>
      {user && <ResetForm user={user} onClose={onClose} />}
    </Modal>
  );
}

function ResetForm({ user, onClose }: { user: UserView; onClose: () => void }) {
  const t = useT();
  const toast = useToast();
  const qc = useQueryClient();
  const [formError, setFormError] = useState<string>();

  const reset = useMutation({
    mutationFn: () => api(`/users/${user.id}/password`, { method: "PUT" }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ["users"] }); toast.success(t("users.resetPassword.done")); onClose(); },
    onError: (e) => setFormError(errorText(e, t)),
  });

  return (
    <>
      <p className="mb-4 text-sm text-muted">{t("users.resetPassword.hint")}</p>
      {formError && <p role="alert" className="mb-4 rounded-lg bg-danger-50 px-3 py-2 text-sm text-danger">{formError}</p>}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose}>{t("common.cancel")}</Button>
        <Button loading={reset.isPending} onClick={() => reset.mutate()}>{t("users.resetPassword")}</Button>
      </div>
    </>
  );
}
