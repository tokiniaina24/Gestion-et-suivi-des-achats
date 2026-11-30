-- Jeu de charge : 50 000 demandes réparties sur 12 mois (S11, mesure de performance)
insert into purchase_requests (
    id, request_number, requester_id, agency_id, service_id, category_id,
    subject, justification, priority, status, request_date, estimated_budget, created_at
)
select gen_random_uuid(),
       'PERF-' || lpad(g::text, 6, '0'),
       (select id from users where email = 'demandeur@example.mg'),
       (select id from agencies where code = 'TOL'),
       (select id from services where code = 'INFO'),
       (select id from categories where code = 'INFO'),
       'Demande de charge ' || g,
       'Justification générée pour la mesure de performance du sprint S11.',
       (array['BASSE','NORMALE','HAUTE','URGENTE'])[1 + (g % 4)]::varchar,
       (array['BROUILLON','EN_ATTENTE_VALIDATION','VALIDEE','REJETEE','COMMANDE_PASSEE'])[1 + (g % 5)]::varchar,
       current_date - ((g % 365) || ' days')::interval,
       100000 + (g % 50) * 50000,
       now() - ((g % 365) || ' days')::interval
from generate_series(1, 50000) g;
