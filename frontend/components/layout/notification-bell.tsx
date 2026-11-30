"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Notification02Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  listNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  unreadNotificationCount,
} from "@/lib/api/resources";
import { formatDateTime } from "@/lib/format";

/** Cloche + panneau de notifications (FR-N2), rafraîchissement toutes les 60 s. */
export function NotificationBell() {
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  const countQuery = useQuery({
    queryKey: ["notifications", "unread-count"],
    queryFn: unreadNotificationCount,
    refetchInterval: 60_000,
  });

  const listQuery = useQuery({
    queryKey: ["notifications", "list"],
    queryFn: () => listNotifications(false, 10),
    enabled: open,
  });

  useEffect(() => {
    if (!open) return;
    const onClick = (event: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", onClick);
    return () => document.removeEventListener("mousedown", onClick);
  }, [open]);

  const readMutation = useMutation({
    mutationFn: markNotificationRead,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  const readAllMutation = useMutation({
    mutationFn: markAllNotificationsRead,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  const count = countQuery.data?.count ?? 0;
  const items = listQuery.data?.content ?? [];

  return (
    <div ref={containerRef} className="relative">
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label={`Notifications${count > 0 ? ` (${count} non lues)` : ""}`}
        onClick={() => setOpen((current) => !current)}
      >
        <HugeiconsIcon icon={Notification02Icon} className="size-4" />
        {count > 0 ? (
          <span className="absolute -top-0.5 -right-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-destructive px-1 text-[0.5625rem] font-semibold text-white">
            {count > 9 ? "9+" : count}
          </span>
        ) : null}
      </Button>

      {open ? (
        <div className="absolute right-0 z-20 mt-2 w-96 rounded-md border border-border bg-card p-2 shadow-lg">
          <div className="flex items-center justify-between px-1 pb-2">
            <span className="text-xs font-medium">Notifications</span>
            <Button
              variant="ghost"
              size="sm"
              disabled={count === 0 || readAllMutation.isPending}
              onClick={() => readAllMutation.mutate()}
            >
              Tout marquer lu
            </Button>
          </div>

          <div className="flex max-h-96 flex-col gap-1 overflow-y-auto">
            {listQuery.isPending ? (
              <p className="px-2 py-4 text-center text-xs text-muted-foreground">Chargement…</p>
            ) : items.length === 0 ? (
              <p className="px-2 py-6 text-center text-xs text-muted-foreground">
                Aucune notification pour le moment.
              </p>
            ) : (
              items.map((notification) => (
                <div
                  key={notification.id}
                  className="rounded-md border border-border/70 px-2.5 py-2 text-xs hover:bg-muted/40"
                >
                  <div className="flex items-start justify-between gap-2">
                    <Link
                      href={notification.link ?? "#"}
                      className="font-medium hover:underline"
                      onClick={() => {
                        if (!notification.readAt) readMutation.mutate(notification.id);
                        setOpen(false);
                      }}
                    >
                      {notification.title}
                    </Link>
                    {!notification.readAt ? <Badge variant="warning">Nouveau</Badge> : null}
                  </div>
                  {notification.message ? (
                    <p className="mt-0.5 text-[0.6875rem] text-muted-foreground">{notification.message}</p>
                  ) : null}
                  <p className="mt-1 text-[0.625rem] text-muted-foreground">
                    {formatDateTime(notification.createdAt)}
                  </p>
                </div>
              ))
            )}
          </div>
        </div>
      ) : null}
    </div>
  );
}
