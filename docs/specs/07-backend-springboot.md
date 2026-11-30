# 07 — Architecture backend (Spring Boot 4)

## 7.1 Principes

1. **Architecture par domaine** (package par fonctionnalité), et non par couche technique : `purchasing`, `catalog`, `identity`, `documents`, `dashboard`…
2. Chaque domaine contient ses propres `api` (contrôleurs), `service` (métier transactionnel), `domain` (entités), `repo` (Spring Data), `dto`, `mapper`.
3. **Les entités JPA ne sortent jamais du service** : les contrôleurs exposent des DTO (`record`).
4. **Les transitions d'état passent par une méthode de service nommée** (`submit()`, `approve()`, `receive()`) — jamais un `setStatus()` public.
5. Les contrôleurs ne contiennent aucune règle : validation d'entrée (Bean Validation), appel du service, mapping de la réponse.
6. Pas de dépendance circulaire entre domaines : `purchasing` peut lire `catalog` via son service public, l'inverse est interdit.

## 7.2 Arborescence cible

```
backend/src/main/java/mg/udx/projet_gest/
├── ProjetGestApplication.java
├── config/
│   ├── SecurityConfig.java          # filter chain, CORS, password encoder
│   ├── OpenApiConfig.java           # springdoc, sécurité Bearer
│   ├── JacksonConfig.java           # BigDecimal, dates ISO, no nulls inutiles
│   ├── WebConfig.java               # CORS, converters
│   └── WebSocketConfig.java         # /ws notifications (P2)
├── common/
│   ├── error/ (ApiException, ErrorCode, GlobalExceptionHandler, ProblemFactory)
│   ├── web/ (PageResponse, PageRequestFactory, IdempotencyInterceptor)
│   ├── audit/ (Auditable, AuditRecorder, AuditEvent)
│   └── util/ (Money, Dates)
├── security/
│   ├── JwtService.java
│   ├── JwtAuthenticationFilter.java
│   ├── AppUserDetails.java          # id, roles, agencyId, serviceId
│   ├── SecurityUtils.java           # currentUser(), requireScope()
│   └── ScopeGuard.java              # filtrage par périmètre
├── identity/
│   ├── user/ (User, UserRepository, UserService, UserController, dto/)
│   ├── role/
│   ├── agency/
│   └── service/  (ServiceEntity — attention au nom `Service`)
├── catalog/
│   ├── category/
│   ├── item/
│   └── supplier/
├── purchasing/
│   ├── request/ (PurchaseRequest, Line, RequestService, RequestController, RequestWorkflow)
│   ├── approval/
│   ├── quote/
│   ├── order/
│   ├── reception/
│   └── assignment/
├── documents/ (Document, StoragePort, LocalStorage, S3Storage, DocumentService)
├── numbering/ (NumberSequence, NumberingService)
├── notification/ (Notification, NotificationService, NotificationSender)
├── dashboard/ (DashboardQueryRepository — JDBC, DashboardService, DashboardController)
└── settings/
```

`ServiceEntity` : le nom `Service` entre en collision avec `@Service` et `org.springframework…Service` ; on nomme l'entité `ServiceEntity` / `OrgService` et la table `services`.

## 7.3 Couches et responsabilités

| Couche | Contenu | Interdits |
| --- | --- | --- |
| `api` | `@RestController`, `@Valid`, codes HTTP, `@PreAuthorize` | logique métier, accès direct aux repositories |
| `service` | Règles métier, transactions, orchestration, journalisation d'audit | connaître `HttpServletRequest`, renvoyer des entités au contrôleur |
| `repo` | `JpaRepository`, requêtes dérivées, `@Query` pour les recherches | règles métier |
| `domain` | Entités, énumérations, invariants locaux | dépendance à Spring Web |
| `dto` | `record` d'entrée/sortie, validations | entités JPA |

## 7.4 Transactions

- `@Transactional` sur les méthodes d'écriture du service ; `readOnly = true` sur les lectures.
- Une transition d'état + son entrée d'audit + la notification sont **dans la même transaction**.
- Les notifications temps réel (WebSocket) et les emails sont émis **après commit** (`@TransactionalEventListener(phase = AFTER_COMMIT)`).
- Aucune transaction ouverte pendant un appel réseau sortant (stockage, SMTP).

## 7.5 Sécurité

```java
@Bean
SecurityFilterChain api(HttpSecurity http) throws Exception {
    return http
        .cors(Customizer.withDefaults())
        .csrf(csrf -> csrf.disable())                       // API stateless, cookie SameSite=Lax + Bearer
        .sessionManagement(s -> s.sessionCreationPolicy(STATELESS))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/v1/auth/login", "/api/v1/auth/refresh").permitAll()
            .requestMatchers("/v3/api-docs/**", "/swagger-ui/**").permitAll()
            .anyRequest().authenticated())
        .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
        .exceptionHandling(e -> e
            .authenticationEntryPoint(problemAuthenticationEntryPoint())
            .accessDeniedHandler(problemAccessDeniedHandler()))
        .build();
}
```

- **JWT HS256** (secret ≥ 256 bits en variable d'environnement) ; claims `sub`, `roles`, `agencyId`, `serviceId`, `exp`, `jti`.
- Filtre : parse, vérifie signature/expiration, construit `UsernamePasswordAuthenticationToken` avec les autorités `ROLE_<CODE>`.
- Autorisation : `@PreAuthorize("hasRole('ADMINISTRATEUR')")` au niveau des contrôleurs **et** vérification de périmètre dans le service (`ScopeGuard.requireAccess(request)`), car un rôle ne suffit pas (un responsable ne voit que son agence).
- Refresh token : aléatoire 256 bits, stocké **haché** (SHA-256) dans `refresh_tokens`, rotation à chaque usage, révocation en cascade à la déconnexion, détection de réutilisation (token révoqué réutilisé → révocation de toute la famille, P1).
- Mots de passe : `DelegatingPasswordEncoder` (BCrypt 10+).
- Limitation : 5 échecs → verrou 15 min (`failed_attempts`, `locked_until`).
- Uploads : contrôle extension + MIME + taille avant écriture ; stockage hors du répertoire servi statiquement ; nom généré.
- En-têtes : `X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy`, HSTS en prod.
- Logs : jamais de mot de passe, token, ni contenu de document ; `traceId` propagé.

## 7.6 Numérotation (`numbering`)

```java
@Service
public class NumberingService {
    // SELECT ... FOR UPDATE sur (document_type, year), puis incrément
    public String next(DocumentType type) { … }   // DA-2026-00125 / BC-2026-0012 / BR-2026-0007 / INFO-2026-015
}
```

- Table `number_sequences(document_type, year, last_value)`, mise à jour dans la transaction métier → un rollback ne consomme pas de numéro.
- Format : `préfixe + "-" + année + "-" + zéro-padding(séquence)` ; padding paramétrable (5 pour les demandes, 4 pour les commandes, 3 pour l'inventaire).
- Le numéro d'une demande est attribué à la **soumission** (BR-D4), ceux d'une commande/réception à la création.

## 7.7 Audit (`common/audit`)

```java
public record AuditEvent(String entityType, UUID entityId, String action,
                         String statusBefore, String statusAfter,
                         UUID actorId, Map<String, Object> payload) {}
```

- Appel explicite depuis les services (`auditRecorder.record(...)`) : plus lisible qu'un aspect magique et permet un payload métier précis.
- Payload JSONB : montants, quantités, fournisseur retenu, motif de rejet.
- `audit_log` : insert-only, aucune API de mise à jour.
- Actions normalisées : `CREATE`, `UPDATE`, `SUBMIT`, `APPROVE`, `REJECT`, `CANCEL`, `QUOTE_ADD`, `QUOTE_RETAIN`, `ORDER_CREATE`, `ORDER_SEND`, `ORDER_CONFIRM`, `RECEIVE`, `ASSIGN`, `REVOKE`, `CLOSE`.

## 7.8 Stockage de documents

```java
public interface StoragePort {
    StoredFile store(InputStream content, String originalName, String mimeType);
    InputStream load(String storageKey);
    void delete(String storageKey);
}
```

- Implémentations : `LocalStorage` (dev, `storage.local.path`) et `S3Storage` (prod, compatible MinIO), sélectionnées par `@ConditionalOnProperty(storage.type)`.
- La clé de stockage = `<entityType>/<yyyy>/<MM>/<uuid>.<ext>` ; le nom d'origine reste en base.
- Téléchargement : contrôle d'accès sur l'entité porteuse, en-tête `Content-Disposition`, `X-Content-Type-Options: nosniff`.

## 7.9 Erreurs

- `ApiException extends RuntimeException` portant un `ErrorCode` (liste du document 05) et un statut HTTP.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) traduit :
  - `MethodArgumentNotValidException` → 400 `VALIDATION_ERROR` + `fieldErrors`
  - `ApiException` → son code
  - `ObjectOptimisticLockingFailureException` → 409 `CONFLICT`
  - `DataIntegrityViolationException` → 409 avec code déduit (doublon devis, numéro)
  - `MaxUploadSizeExceededException` → 413 `FILE_TOO_LARGE`
  - `Exception` → 500 `INTERNAL_ERROR` (message générique, trace complète dans les logs)
- Réponse au format `ProblemDetail` enrichie (`code`, `traceId`, `fieldErrors`) — jamais de stacktrace renvoyée.

## 7.10 Persistance

- **JPA/Hibernate** pour le transactionnel.
- **JDBC (`JdbcClient`)** pour le tableau de bord et les rapports : requêtes d'agrégat lisibles et rapides, sans bataille de fetch joins.
- `spring.jpa.open-in-view=false` ; les DTO sont assemblés dans la transaction.
- **Une entité reçue en paramètre d'un service peut être détachée** : les méthodes d'écriture rechargent l'entité par son identifiant dans leur propre transaction. Sans cela, la modification est silencieusement perdue (constaté sur le changement de mot de passe en S1).
- Requêtes de liste : `Specification` (filtres dynamiques) + `Pageable` (tri validé contre une liste blanche de champs pour éviter les erreurs 500 sur un tri inconnu).
- Pagination : `PageResponse<T>` maison, jamais `Page<T>` sérialisé directement (avertissement Spring).
- Index : voir doc 04 §4.7 ; toute requête lente (> 100 ms) doit être expliquée (`EXPLAIN ANALYZE`) et indexée.

## 7.11 Configuration et profils

```yaml
# application.yml
spring:
  application.name: projet-gest
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5433/projet_gest}
    username: ${DB_USER:myuser}
    password: ${DB_PASSWORD:secret}
  jpa:
    hibernate.ddl-auto: validate
    open-in-view: false
    properties.hibernate.jdbc.time_zone: UTC
  flyway:
    enabled: true
    locations: classpath:db/migration
  servlet.multipart:
    max-file-size: 10MB
    max-request-size: 12MB
server:
  port: 8080
  error.include-message: never
app:
  jwt:
    secret: ${JWT_SECRET}          # ≥ 32 octets
    access-token-ttl: PT15M
    refresh-token-ttl: P7D
  storage:
    type: ${STORAGE_TYPE:local}
    local.path: ${STORAGE_PATH:./storage}
  cors.allowed-origins: ${CORS_ORIGINS:http://localhost:3000}
```

- Profils : `dev` (logs SQL, Swagger, storage local), `test` (Testcontainers), `prod` (`application-prod.yml` : Swagger et `/v3/api-docs` désactivés, erreurs sans message interne).
- `backend/compose.yaml` : PostgreSQL 16, base `projet_gest`, utilisateur `projet`, volume persistant et healthcheck — en place et vérifié.

## 7.12 Tests

| Niveau | Outil | Cible |
| --- | --- | --- |
| Unitaire | JUnit 5 + AssertJ + Mockito | `RequestWorkflow`, `ReceptionService` (restant, excédent), `NumberingService`, `ScopeGuard` |
| Intégration | `@SpringBootTest` + Testcontainers PostgreSQL | repositories, migrations Flyway, contrôleurs (`MockMvc`) |
| Sécurité | `spring-security-test` | 401 sans token, 403 hors rôle, 404 hors périmètre |
| Contrat | `MockMvc` + JSON d'exemple | conformité au doc 05 |
| Performance | `@Sql` + jeu de 50 000 demandes | listes < 400 ms |

Les scénarios du document 09 sont la référence des tests d'intégration : un scénario accepté = au moins un test automatisé.

## 7.13 Commandes

```bash
# base de données
cd backend && docker compose up -d

# backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
./mvnw verify

# frontend
cd frontend && npm install && npm run dev
```

Dépendances à ajouter au `pom.xml` (absentes aujourd'hui) :

```xml
<dependency><groupId>org.flywaydb</groupId><artifactId>flyway-core</artifactId></dependency>
<dependency><groupId>org.flywaydb</groupId><artifactId>flyway-database-postgresql</artifactId></dependency>
<!-- Spring Boot 4 a modularisé l'auto-configuration : sans ce module, Flyway est
     sur le classpath mais n'est jamais exécuté (piège vérifié en S0). -->
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-flyway</artifactId></dependency>
<dependency><groupId>org.postgresql</groupId><artifactId>postgresql</artifactId><scope>runtime</scope></dependency>
<dependency><groupId>org.springdoc</groupId><artifactId>springdoc-openapi-starter-webmvc-ui</artifactId><version>3.2.0</version></dependency>
<dependency><groupId>com.github.librepdf</groupId><artifactId>openpdf</artifactId><version>2.0.3</version></dependency>
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-validation</artifactId></dependency>
<dependency><groupId>org.projectlombok</groupId><artifactId>lombok</artifactId><optional>true</optional></dependency>
<!-- tests -->
<dependency><groupId>org.testcontainers</groupId><artifactId>postgresql</artifactId><scope>test</scope></dependency>
<dependency><groupId>org.springframework.security</groupId><artifactId>spring-security-test</artifactId><scope>test</scope></dependency>
```

> **Vérifié en S0** : `springdoc-openapi-starter-webmvc-ui:3.2.0` fonctionne avec Spring Boot 4.1.2 (document généré sur `/v3/api-docs`, Swagger UI servi). Le fallback « fichier `openapi.yaml` écrit à la main » reste la parade si une montée de version casse la compatibilité.

## 7.14 Risques techniques connus

| Risque | Impact | Parade |
| --- | --- | --- |
| Spring Boot 4.1 très récent : écosystème (springdoc, MapStruct) en retard | Blocage sur l'outillage | **Levée en S0** : springdoc 3.2.0 fonctionne avec Boot 4.1.2 ; mappers manuels (pas de MapStruct) |
| Auto-configuration modularisée dans Boot 4 : `flyway-core` seul ne suffit pas | Migrations silencieusement absentes | Ajouter `org.springframework.boot:spring-boot-flyway` ; vérifier les logs `FlywayExecutor` au premier démarrage |
| Jackson 3 par défaut dans Boot 4 (`tools.jackson.databind.ObjectMapper`) | Un bean `ObjectMapper` déclaré en `com.fasterxml.jackson` est introuvable au démarrage | Importer `tools.jackson.databind.ObjectMapper` ; Jackson 2 ne reste que pour les dépendances tierces (jjwt) |
| `spring-boot-starter-data-jdbc` **et** `-data-jpa` présents | Confusion sur les repositories | JPA pour le transactionnel, `JdbcClient` uniquement dans `dashboard` |
| Réceptions concurrentes sur la même commande | Sur-réception | Verrou pessimiste sur la commande (`SELECT … FOR UPDATE`) pendant l'enregistrement |
| Calcul du restant en mémoire | Incohérence | Toujours recalculer en SQL agrégé, jamais à partir d'un champ dénormalisé |
| Fuseau horaire | Dates décalées d'un jour | `timestamptz` + `hibernate.jdbc.time_zone=UTC`, affichage en `Indian/Antananarivo` |
