"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { qk } from "@/lib/api/query-keys";
import { createAgency, createService, listAgencies, listServices } from "@/lib/api/resources";

export default function OrganizationPage() {
  const queryClient = useQueryClient();
  const [error, setError] = useState<string | null>(null);

  const [agencyCode, setAgencyCode] = useState("");
  const [agencyName, setAgencyName] = useState("");
  const [agencyCity, setAgencyCity] = useState("");

  const [serviceCode, setServiceCode] = useState("");
  const [serviceName, setServiceName] = useState("");
  const [serviceAgency, setServiceAgency] = useState("");

  const organizationQuery = useQuery({
    queryKey: qk.organization.all,
    queryFn: async () => ({ agencies: await listAgencies(true), services: await listServices(true) }),
  });

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: qk.organization.all });
  };

  const addAgency = useMutation({
    mutationFn: () => createAgency({ code: agencyCode, name: agencyName, city: agencyCity, active: true }),
    onSuccess: () => {
      setAgencyCode("");
      setAgencyName("");
      setAgencyCity("");
      refresh();
    },
    onError: (err: Error) => setError(err.message),
  });

  const addService = useMutation({
    mutationFn: () =>
      createService({ code: serviceCode, name: serviceName, agencyId: serviceAgency || null, active: true }),
    onSuccess: () => {
      setServiceCode("");
      setServiceName("");
      refresh();
    },
    onError: (err: Error) => setError(err.message),
  });

  const agencies = organizationQuery.data?.agencies ?? [];
  const services = organizationQuery.data?.services ?? [];

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Agences et services"
        description="Structure organisationnelle utilisée pour rattacher les comptes, les demandes et le périmètre de validation."
      />

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
          {error}
        </p>
      ) : null}

      {organizationQuery.isError ? (
        <ErrorState error={organizationQuery.error} onRetry={() => void organizationQuery.refetch()} />
      ) : (
        <div className="grid gap-3 lg:grid-cols-2">
          <Card>
            <CardHeader>
              <CardTitle>Agences</CardTitle>
              <CardDescription>{agencies.length} agence(s) déclarée(s)</CardDescription>
            </CardHeader>
            <CardContent className="flex flex-col gap-3">
              <form
                className="grid grid-cols-[80px_1fr_1fr_auto] items-end gap-1.5"
                onSubmit={(event) => {
                  event.preventDefault();
                  setError(null);
                  addAgency.mutate();
                }}
              >
                <div className="flex flex-col gap-1">
                  <label htmlFor="agency-code" className="text-[0.625rem] font-medium text-muted-foreground">
                    Code
                  </label>
                  <Input id="agency-code" value={agencyCode} onChange={(e) => setAgencyCode(e.target.value)} required />
                </div>
                <div className="flex flex-col gap-1">
                  <label htmlFor="agency-name" className="text-[0.625rem] font-medium text-muted-foreground">
                    Nom
                  </label>
                  <Input id="agency-name" value={agencyName} onChange={(e) => setAgencyName(e.target.value)} required />
                </div>
                <div className="flex flex-col gap-1">
                  <label htmlFor="agency-city" className="text-[0.625rem] font-medium text-muted-foreground">
                    Ville
                  </label>
                  <Input id="agency-city" value={agencyCity} onChange={(e) => setAgencyCity(e.target.value)} />
                </div>
                <Button type="submit" size="sm" disabled={addAgency.isPending}>
                  Ajouter
                </Button>
              </form>

              <div className="overflow-hidden rounded-md border border-border">
                <Table>
                  <TableHeader>
                    <TableRow className="hover:bg-transparent">
                      <TableHead>Code</TableHead>
                      <TableHead>Nom</TableHead>
                      <TableHead>Ville</TableHead>
                      <TableHead>Statut</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {agencies.map((agency) => (
                      <TableRow key={agency.id}>
                        <TableCell className="font-mono text-xs">{agency.code}</TableCell>
                        <TableCell>{agency.name}</TableCell>
                        <TableCell className="text-xs text-muted-foreground">{agency.city ?? "—"}</TableCell>
                        <TableCell>
                          {agency.active ? (
                            <Badge variant="success">Active</Badge>
                          ) : (
                            <Badge variant="secondary">Inactive</Badge>
                          )}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Services</CardTitle>
              <CardDescription>{services.length} service(s) déclaré(s)</CardDescription>
            </CardHeader>
            <CardContent className="flex flex-col gap-3">
              <form
                className="grid grid-cols-[80px_1fr_1fr_auto] items-end gap-1.5"
                onSubmit={(event) => {
                  event.preventDefault();
                  setError(null);
                  addService.mutate();
                }}
              >
                <div className="flex flex-col gap-1">
                  <label htmlFor="service-code" className="text-[0.625rem] font-medium text-muted-foreground">
                    Code
                  </label>
                  <Input id="service-code" value={serviceCode} onChange={(e) => setServiceCode(e.target.value)} required />
                </div>
                <div className="flex flex-col gap-1">
                  <label htmlFor="service-name" className="text-[0.625rem] font-medium text-muted-foreground">
                    Nom
                  </label>
                  <Input id="service-name" value={serviceName} onChange={(e) => setServiceName(e.target.value)} required />
                </div>
                <div className="flex flex-col gap-1">
                  <label htmlFor="service-agency" className="text-[0.625rem] font-medium text-muted-foreground">
                    Agence
                  </label>
                  <Select id="service-agency" value={serviceAgency} onChange={(e) => setServiceAgency(e.target.value)}>
                    <option value="">—</option>
                    {agencies.map((agency) => (
                      <option key={agency.id} value={agency.id}>
                        {agency.name}
                      </option>
                    ))}
                  </Select>
                </div>
                <Button type="submit" size="sm" disabled={addService.isPending}>
                  Ajouter
                </Button>
              </form>

              <div className="overflow-hidden rounded-md border border-border">
                <Table>
                  <TableHeader>
                    <TableRow className="hover:bg-transparent">
                      <TableHead>Code</TableHead>
                      <TableHead>Nom</TableHead>
                      <TableHead>Agence</TableHead>
                      <TableHead>Statut</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {services.map((service) => (
                      <TableRow key={service.id}>
                        <TableCell className="font-mono text-xs">{service.code}</TableCell>
                        <TableCell>{service.name}</TableCell>
                        <TableCell className="text-xs text-muted-foreground">
                          {service.agency?.name ?? "—"}
                        </TableCell>
                        <TableCell>
                          {service.active ? (
                            <Badge variant="success">Actif</Badge>
                          ) : (
                            <Badge variant="secondary">Inactif</Badge>
                          )}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
}
