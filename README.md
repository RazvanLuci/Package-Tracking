# Distributed application for tracking package deliveries

Proiect SCD: server Java Spring + MySQL, frontend Vue, aplicație Android, integrare AI (Ollama).

```
src/                          server (Spring Boot 3, Java 17)
packagetracking-frontend/     frontend (Vue 3 + Vuetify, Vite)
android-app/                  aplicația mobilă (Kotlin, deschide în Android Studio)
docs/                         diagrame (.mmd sursă + .png): bloc, use-case, secvențială, ER, stări
```

## Pornire rapidă

**1. Server** (necesită JDK 17+ și Maven)

```bash
# varianta fără MySQL (bază în memorie, util pentru demo):
mvn spring-boot:run -Dspring-boot.run.profiles=h2

# varianta MySQL: creează schema o dată, apoi pornește
#   CREATE DATABASE packagetracking CHARACTER SET utf8mb4;
# user/parolă din variabilele DB_USER / DB_PASSWORD (implicit root/root)
mvn spring-boot:run

mvn test        # teste unitare + integrare (H2)
```

La prima pornire pe o bază goală se inserează date demo (clienți, curieri, vehicule, colete în diverse stări,
unul întârziat). Dezactivare: `app.seed-demo-data=false` în `application.properties`.

**2. Frontend**

```bash
cd packagetracking-frontend
npm install
npm run serve        # http://localhost:5173  (serverul trebuie să ruleze pe :8080)
```
Altă adresă de server: `VITE_API_URL=http://host:8080 npm run serve`.

**3. Mobil** – deschide `android-app/` în Android Studio și rulează pe emulator
(adresa implicită `http://10.0.2.2:8080`). Pe telefon real: tab-ul **Live** → introdu adresa PC-ului → *Salvează și reconectează*.

**4. AI** – instalează Ollama, descarcă un model (`ollama pull llama3.2:1b`) și pune numele în `app.ollama.model`.
Fără Ollama, chatul răspunde tot, dar cu un text generat din date (fără model).

## Cum acoperă cerințele

| Cerință | Implementare |
|---|---|
| **DB: min 8 tabele, 3-4 coloane, relații** | 9 tabele: `customers, warehouses, couriers, vehicles, parcels, tracking_events, deliveries, payments, notifications` (FK-uri în `docs/er-diagram.png`) |
| **Server: min 12 endpoint-uri CRUD** | 5 × `customers`, `couriers`, `vehicles`, `warehouses`, `packages` (GET all, GET id, POST, PUT, DELETE) = 25 |
| **Min 5 endpoint-uri complexe, min 2 cu custom query** | `GET /packages/search` (filtru multi-criteriu, `@Query`), `GET /packages/overdue` (`@Query`), `POST /packages/{id}/assign` (alegere curier + vehicul după încărcare/capacitate), `POST /packages/{id}/status` (mașină de stări), `POST /packages/{id}/pay`, `GET /packages/track/{cod}`, `GET /couriers/{id}/workload`, `GET /stats` (agregări `@Query` group by), `GET /customers/{id}/packages` |
| **Server activ** | WebSocket/STOMP (`/ws`, `/topic/parcels`, `/topic/customers/{id}`) + `OverdueScheduler` (verifică la 60 s coletele întârziate și trimite alerte) |
| **Frontend: min 10 funcționalități, 3 complexe** | panou cu statistici live; listare/filtrare colete; creare; editare; ștergere; atribuire automată; schimbare status; plată; urmărire cu timeline; CRUD clienți/curieri/vehicule/depozite; încărcare curier; flux de notificări live; chat AI |
| **Mobil: min 3 operații** | urmărire după cod, colete filtrate pe client/status, trimitere date (status/plată), notificări live pe dispozitiv |
| **AI** | chatbot (`POST /api/chat`): întrebarea este îmbogățită cu datele reale ale coletului/statisticile și trimisă la Ollama |
| **Documentație** | `docs/`: diagramă bloc, use-case, secvențială, ER, stări (fișiere digitale, nimic tipărit) |
| **Consistență** | nu se poate livra un colet fără atribuire; tranzițiile de status sunt validate (409 la tranziții invalide); capacitate vehicul și limită de 5 livrări active/curier verificate; plata o singură dată |

## Reguli de business

- Preț = 10 RON + 2,5 RON/kg. Cod de urmărire generat: `PT-XXXXXXXX`.
- Fluxul statusului: `CREATED → ASSIGNED → IN_TRANSIT → OUT_FOR_DELIVERY → DELIVERED` (sau `FAILED → ASSIGNED`, `CANCELLED`) – `docs/state-diagram.png`.
- Editarea unui colet: doar în `CREATED`. Ștergerea: doar `CREATED` / `CANCELLED`.

## Prezentare (AI coding vs vibe coding)

Puncte de arătat: arhitectura (`docs/block-diagram.png`), mașina de stări în `ParcelStatus`, logica din `ParcelService`
(validări, alegere curier/vehicul), testele din `src/test`, notificările live (deschide web + mobil și schimbă un status).
