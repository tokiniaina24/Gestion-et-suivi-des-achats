"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Copy01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { ApiError } from "@/lib/api/client";
import {
  createUser,
  updateUser,
  updateUserRoles,
  type OrganizationItem,
  type ServiceItem,
} from "@/lib/api/resources";
import type { UserSummary } from "@/lib/api/types";

export const ROLES = [
  { code: "ADMINISTRATEUR", label: "Administrateur" },
  { code: "DEMANDEUR", label: "Demandeur" },
  { code: "RESPONSABLE", label: "Responsable" },
  { code: "GESTIONNAIRE", label: "Gestionnaire achats" },
  { code: "AUDITEUR", label: "Auditeur" },
] as const;

const schema = z.object({
  employeeNumber: z.string().max(30).optional(),
  firstName: z.string().min(1, "Prénom obligatoire").max(80),
  lastName: z.string().min(1, "Nom obligatoire").max(80),
  email: z.string().min(1, "Email obligatoire").email("Adresse invalide").max(160),
  phone: z.string().max(30).optional(),
  agencyId: z.string().optional(),
  serviceId: z.string().optional(),
  roles: z.array(z.string()).min(1, "Au moins un rôle"),
});

type FormValues = z.infer<typeof schema>;

type UserFormProps = {
  user?: UserSummary;
  agencies: OrganizationItem[];
  services: ServiceItem[];
  onSaved: (message: string, temporaryPassword?: string) => void;
};

/** Création et modification d'un compte ; les rôles passent par le même formulaire. */
export function UserForm({ user, agencies, services, onSaved }: UserFormProps) {
  const [serverError, setServerError] = useState<string | null>(null);
  const isEdit = Boolean(user);

  const {
    register,
    handleSubmit,
    watch,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      employeeNumber: user?.employeeNumber ?? "",
      firstName: user?.firstName ?? "",
      lastName: user?.lastName ?? "",
      email: user?.email ?? "",
      phone: user?.phone ?? "",
      agencyId: user?.agency?.id ?? "",
      serviceId: user?.service?.id ?? "",
      roles: user?.roles ?? ["DEMANDEUR"],
    },
  });

  // eslint-disable-next-line react-hooks/incompatible-library -- react-hook-form expose un `watch` non mémoïsable ; acceptable sur un formulaire de panneau.
  const selectedRoles = watch("roles");

  const toggleRole = (code: string) => {
    const next = selectedRoles.includes(code)
      ? selectedRoles.filter((role) => role !== code)
      : [...selectedRoles, code];
    setValue("roles", next, { shouldValidate: true });
  };

  const onSubmit = async (values: FormValues) => {
    setServerError(null);
    try {
      if (user) {
        await updateUser(user.id, {
          firstName: values.firstName,
          lastName: values.lastName,
          email: values.email,
          phone: values.phone,
          agencyId: values.agencyId || null,
          serviceId: values.serviceId || null,
        });
        await updateUserRoles(user.id, values.roles);
        onSaved("Compte mis à jour.");
      } else {
        const created = await createUser({
          employeeNumber: values.employeeNumber ?? "",
          firstName: values.firstName,
          lastName: values.lastName,
          email: values.email,
          phone: values.phone,
          agencyId: values.agencyId || null,
          serviceId: values.serviceId || null,
          roles: values.roles,
        });
        onSaved("Compte créé.", created.temporaryPassword);
      }
    } catch (error) {
      const message =
        error instanceof ApiError
          ? Object.values(error.fieldErrors)[0] ?? error.message
          : "Enregistrement impossible pour le moment.";
      setServerError(message);
    }
  };

  return (
    <form onSubmit={handleSubmit(onSubmit)} className="flex flex-col gap-3" noValidate>
      {!isEdit ? (
        <div className="flex flex-col gap-1">
          <label htmlFor="employeeNumber" className="text-xs font-medium">
            Matricule
          </label>
          <Input id="employeeNumber" placeholder="DEM-002" {...register("employeeNumber")} />
          {errors.employeeNumber ? <p className="text-[0.6875rem] text-destructive">{errors.employeeNumber.message}</p> : null}
        </div>
      ) : null}

      <div className="grid grid-cols-2 gap-2">
        <div className="flex flex-col gap-1">
          <label htmlFor="firstName" className="text-xs font-medium">
            Prénom
          </label>
          <Input id="firstName" {...register("firstName")} />
          {errors.firstName ? <p className="text-[0.6875rem] text-destructive">{errors.firstName.message}</p> : null}
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor="lastName" className="text-xs font-medium">
            Nom
          </label>
          <Input id="lastName" {...register("lastName")} />
          {errors.lastName ? <p className="text-[0.6875rem] text-destructive">{errors.lastName.message}</p> : null}
        </div>
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="email" className="text-xs font-medium">
          Email
        </label>
        <Input id="email" type="email" {...register("email")} />
        {errors.email ? <p className="text-[0.6875rem] text-destructive">{errors.email.message}</p> : null}
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="phone" className="text-xs font-medium">
          Téléphone
        </label>
        <Input id="phone" placeholder="+261 34 00 000 00" {...register("phone")} />
      </div>

      <div className="grid grid-cols-2 gap-2">
        <div className="flex flex-col gap-1">
          <label htmlFor="agencyId" className="text-xs font-medium">
            Agence
          </label>
          <Select id="agencyId" {...register("agencyId")}>
            <option value="">—</option>
            {agencies.map((agency) => (
              <option key={agency.id} value={agency.id}>
                {agency.name}
              </option>
            ))}
          </Select>
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor="serviceId" className="text-xs font-medium">
            Service
          </label>
          <Select id="serviceId" {...register("serviceId")}>
            <option value="">—</option>
            {services.map((service) => (
              <option key={service.id} value={service.id}>
                {service.name}
              </option>
            ))}
          </Select>
        </div>
      </div>

      <fieldset className="flex flex-col gap-1.5">
        <legend className="mb-1 text-xs font-medium">Rôles</legend>
        {ROLES.map((role) => {
          const checked = selectedRoles.includes(role.code);
          return (
            <label key={role.code} className="flex items-center gap-2 text-xs">
              <input
                type="checkbox"
                checked={checked}
                onChange={() => toggleRole(role.code)}
                className="size-3.5 rounded border-border accent-primary"
              />
              {role.label}
            </label>
          );
        })}
        {errors.roles ? <p className="text-[0.6875rem] text-destructive">{errors.roles.message}</p> : null}
      </fieldset>

      {serverError ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
          {serverError}
        </p>
      ) : null}

      <Button type="submit" disabled={isSubmitting} className="mt-1">
        {isSubmitting ? "Enregistrement…" : isEdit ? "Enregistrer" : "Créer le compte"}
      </Button>
    </form>
  );
}

export function TemporaryPasswordNotice({ password }: { password: string }) {
  const [copied, setCopied] = useState(false);

  return (
    <div className="mt-3 rounded-md border border-amber-500/40 bg-amber-500/10 p-3">
      <p className="text-xs font-medium">Mot de passe temporaire (affiché une seule fois)</p>
      <div className="mt-1.5 flex items-center gap-2">
        <code className="flex-1 rounded bg-background px-2 py-1 font-mono text-xs">{password}</code>
        <Button
          type="button"
          variant="outline"
          size="icon-sm"
          aria-label="Copier le mot de passe"
          onClick={() => {
            void navigator.clipboard.writeText(password);
            setCopied(true);
          }}
        >
          <HugeiconsIcon icon={Copy01Icon} className="size-3.5" />
        </Button>
      </div>
      <p className="mt-1.5 text-[0.625rem] text-muted-foreground">
        {copied ? "Copié. " : ""}À communiquer à l&apos;utilisateur ; il devra le changer à la première connexion.
      </p>
    </div>
  );
}
