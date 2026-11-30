"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { AlertCircleIcon, LockPasswordIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api/client";
import { useAuth } from "@/features/auth/auth-context";

const schema = z.object({
  email: z.string().min(1, "L'email est obligatoire").email("Adresse email invalide"),
  password: z.string().min(1, "Le mot de passe est obligatoire"),
});

type FormValues = z.infer<typeof schema>;

function LoginForm() {
  const { login } = useAuth();
  const router = useRouter();
  const searchParams = useSearchParams();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({ resolver: zodResolver(schema), defaultValues: { email: "", password: "" } });

  const onSubmit = async (values: FormValues) => {
    setServerError(null);
    try {
      const user = await login(values.email, values.password);
      const next = searchParams.get("next");
      router.replace(next && next.startsWith("/") ? next : user.mustChangePassword ? "/mot-de-passe" : "/");
    } catch (error) {
      setServerError(
        error instanceof ApiError ? error.message : "Connexion impossible. Vérifiez votre réseau.",
      );
    }
  };

  return (
    <form onSubmit={handleSubmit(onSubmit)} className="flex flex-col gap-3" noValidate>
      <div className="flex flex-col gap-1">
        <label htmlFor="email" className="text-xs font-medium">
          Adresse email
        </label>
        <Input
          id="email"
          type="email"
          autoComplete="username"
          placeholder="prenom.nom@example.mg"
          aria-invalid={Boolean(errors.email)}
          {...register("email")}
        />
        {errors.email ? <p className="text-[0.6875rem] text-destructive">{errors.email.message}</p> : null}
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="password" className="text-xs font-medium">
          Mot de passe
        </label>
        <Input
          id="password"
          type="password"
          autoComplete="current-password"
          placeholder="••••••••••"
          aria-invalid={Boolean(errors.password)}
          {...register("password")}
        />
        {errors.password ? <p className="text-[0.6875rem] text-destructive">{errors.password.message}</p> : null}
      </div>

      {serverError ? (
        <div
          role="alert"
          className="flex items-start gap-1.5 rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive"
        >
          <HugeiconsIcon icon={AlertCircleIcon} className="mt-px size-3.5 shrink-0" />
          <span>{serverError}</span>
        </div>
      ) : null}

      <Button type="submit" disabled={isSubmitting} className="mt-1 h-8 w-full">
        {isSubmitting ? "Connexion…" : "Se connecter"}
      </Button>
    </form>
  );
}

export default function LoginPage() {
  return (
    <div className="grid min-h-dvh place-items-center bg-muted/30 px-4 py-10">
      <div className="w-full max-w-sm">
        <div className="mb-6 flex flex-col items-center gap-2 text-center">
          <div className="grid size-10 place-items-center rounded-lg bg-primary text-primary-foreground">
            <HugeiconsIcon icon={LockPasswordIcon} className="size-5" />
          </div>
          <div>
            <h1 className="text-base font-semibold tracking-tight">Gestion et suivi des achats</h1>
            <p className="text-xs text-muted-foreground">Connectez-vous pour accéder à votre espace.</p>
          </div>
        </div>

        <div className="rounded-lg border border-border bg-card p-5">
          <Suspense fallback={<div className="h-40" />}>
            <LoginForm />
          </Suspense>
        </div>

        {process.env.NODE_ENV !== "production" ? (
          <div className="mt-4 rounded-md border border-dashed border-border px-3 py-2">
            <p className="text-[0.625rem] font-medium text-muted-foreground">Comptes de démonstration</p>
            <ul className="mt-1 space-y-0.5 text-[0.625rem] text-muted-foreground/80">
              <li>admin@example.mg · Admin@2026</li>
              <li>demandeur@example.mg · Demo@2026x</li>
              <li>responsable@example.mg · Demo@2026x</li>
              <li>gestionnaire@example.mg · Demo@2026x</li>
            </ul>
          </div>
        ) : null}
      </div>
    </div>
  );
}
