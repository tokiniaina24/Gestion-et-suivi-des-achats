"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { changePassword } from "@/lib/api/auth";
import { ApiError } from "@/lib/api/client";

const schema = z
  .object({
    currentPassword: z.string().min(1, "Mot de passe actuel obligatoire"),
    newPassword: z
      .string()
      .min(10, "Au moins 10 caractères")
      .regex(/[A-Z]/, "Au moins une majuscule")
      .regex(/[a-z]/, "Au moins une minuscule")
      .regex(/\d/, "Au moins un chiffre"),
    confirmation: z.string().min(1, "Confirmation obligatoire"),
  })
  .refine((values) => values.newPassword === values.confirmation, {
    message: "La confirmation ne correspond pas",
    path: ["confirmation"],
  });

type FormValues = z.infer<typeof schema>;

export default function ChangePasswordPage() {
  const router = useRouter();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { currentPassword: "", newPassword: "", confirmation: "" },
  });

  const onSubmit = async (values: FormValues) => {
    setServerError(null);
    try {
      await changePassword(values.currentPassword, values.newPassword);
      router.replace("/");
    } catch (error) {
      setServerError(
        error instanceof ApiError
          ? Object.values(error.fieldErrors)[0] ?? error.message
          : "Modification impossible pour le moment.",
      );
    }
  };

  return (
    <div className="mx-auto flex max-w-md flex-col gap-4">
      <div className="flex flex-col gap-1">
        <h1 className="text-lg font-semibold tracking-tight">Changer de mot de passe</h1>
        <p className="text-xs text-muted-foreground">
          Obligatoire à la première connexion. Minimum 10 caractères, une majuscule, une minuscule et un chiffre.
        </p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Sécurité du compte</CardTitle>
          <CardDescription>Le nouveau mot de passe remplace immédiatement l&apos;ancien.</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit(onSubmit)} className="flex flex-col gap-3" noValidate>
            <div className="flex flex-col gap-1">
              <label htmlFor="currentPassword" className="text-xs font-medium">
                Mot de passe actuel
              </label>
              <Input id="currentPassword" type="password" autoComplete="current-password" {...register("currentPassword")} />
              {errors.currentPassword ? (
                <p className="text-[0.6875rem] text-destructive">{errors.currentPassword.message}</p>
              ) : null}
            </div>

            <div className="flex flex-col gap-1">
              <label htmlFor="newPassword" className="text-xs font-medium">
                Nouveau mot de passe
              </label>
              <Input id="newPassword" type="password" autoComplete="new-password" {...register("newPassword")} />
              {errors.newPassword ? (
                <p className="text-[0.6875rem] text-destructive">{errors.newPassword.message}</p>
              ) : null}
            </div>

            <div className="flex flex-col gap-1">
              <label htmlFor="confirmation" className="text-xs font-medium">
                Confirmation
              </label>
              <Input id="confirmation" type="password" autoComplete="new-password" {...register("confirmation")} />
              {errors.confirmation ? (
                <p className="text-[0.6875rem] text-destructive">{errors.confirmation.message}</p>
              ) : null}
            </div>

            {serverError ? (
              <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
                {serverError}
              </p>
            ) : null}

            <Button type="submit" disabled={isSubmitting} className="mt-1">
              {isSubmitting ? "Enregistrement…" : "Enregistrer"}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
