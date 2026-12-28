# Alquimista Barbershop — Online Booking System

**Java · Spring Boot · Angular · PostgreSQL**

[![Quality checks](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml/badge.svg?branch=main)](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml)

Full-stack booking system built for a real barbershop in Teresina, Brazil, to organize appointments, prevent scheduling conflicts and simplify customer service. The application is deployed to production with public booking and individual staff dashboards.

**[Live application](https://alquimista-barbearia.onrender.com/)** · **[Watch the demo](https://youtu.be/Fw21hxwDbWc)** · [Português](README.md) · [API reference](docs/API.md) · [Availability calendar](#calendar--unavailable-dates) · [Customer retention](#customer-retention--return-reminders) · [Digital loyalty card](#digital-loyalty-card--10-paid-visits--1-free-haircut) · [Run locally](#run-locally)

## Video demo

<a href="https://youtu.be/Fw21hxwDbWc"><img src="https://i.ytimg.com/vi/Fw21hxwDbWc/hqdefault.jpg" alt="Watch the Alquimista Barbershop demo on YouTube"></a>

**[▶ Watch on YouTube — 4K · 1 min 11 s](https://youtu.be/Fw21hxwDbWc)**

Booking, confirmation, individual dashboards, desktop and mobile layouts, and light/dark themes. Recorded in an isolated local environment with fictional data and Portuguese captions.

## Public booking

Professional, service and available time selection with availability calculated from service duration. Responsive interface in light and dark themes.

### Calendar — unavailable dates

Customers can select only dates with available slots for the chosen professional and service. Fully booked, blocked or otherwise unavailable dates are struck through and disabled, with an inline explanation and no disclosure of customer data.

<p align="center"><img src="docs/screenshots/calendario-indisponivel-390.png" alt="Mobile booking calendar with unavailable dates struck through and disabled, and an explanatory legend"></p>

*Screenshot captured during automated browser testing with fictional data, without creating real appointments.*

**Availability rules:**

- A 45-minute grid anchored to each shift's opening time (09:00, 09:45, 10:30, 11:15; 14:00, 14:45, …) respects actual service duration and business hours.
- Existing appointment times and historical duration snapshots are preserved; administrative blocks and exceptional releases are respected.
- Dates remain disabled until the monthly availability check succeeds; an inline retry is offered on failure. Daily availability is refreshed before time selection.
- Overlap validation and compatibility with previously accepted times are retained in the staff dashboard and API, without changing existing data or the database schema.

### Responsive interface

**Desktop — dark theme**

<p align="center"><img src="docs/screenshots/agendamento-escuro-desktop-ouro.png" alt="Desktop — dark theme"></p>

**Desktop — light theme**

<p align="center"><img src="docs/screenshots/agendamento-claro-desktop-ouro.png" alt="Desktop — light theme"></p>

**Mobile — dark theme**

<p align="center"><img src="docs/screenshots/agendamento-escuro-mobile-ouro.png" alt="Mobile — dark theme"></p>

**Mobile — light theme**

<p align="center"><img src="docs/screenshots/agendamento-claro-mobile-ouro.png" alt="Mobile — light theme"></p>

## My contribution

I defined project requirements and priorities based on the barbershop's needs, including variable service durations, per-professional schedule isolation, and the mobile booking experience. I followed the system's development, reproduced usability issues, and validated adjustments to the interface and booking flows.

## Establishment feedback

Confirmation of adoption, feedback and the launch announcement from the barbershop. Images were prepared from the original screenshots, with private information redacted.

<table>
<tr><th>Feedback and visual identity</th><th>Confirmation of adoption</th><th>Launch announcement</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/02-feedback-logo-aprovado-final.png" width="260" alt="Barbershop feedback on the system and logo request, with private information redacted"></td><td align="center" valign="top"><img src="docs/screenshots/01-confirmacao-uso-aprovado-final.png" width="260" alt="Barbershop confirmation of system adoption, with private information redacted"></td><td align="center" valign="top"><img src="docs/screenshots/03-anuncio-lancamento-aprovado-final.png" width="260" alt="Announcement of the online booking launch, with private information redacted"></td></tr>
</table>

**Enhancement requested after the system was adopted:** return reminders based on the customer's preferred haircut frequency (15, 20 or 30 days).

<p align="center">
  <img src="docs/screenshots/feedback-lembrete-retorno.webp" width="420" alt="Barbershop feedback requesting return reminders based on haircut frequency">
</p>

Optional haircut frequency was released on December 8, 2026. Recurring reminders are sent to the assigned professional until a subsequent valid booking. The live retention dashboard includes existing customers and elapsed calendar days. Day-15, day-20, day-25 and day-30 milestones for customers without a selected frequency are live. [Free scheduled processing](docs/LEMBRETES_AGENDADOS.md) is configured; the first real execution remains to be verified. No automatic customer messages or keep-alive requests are used. Physical-device validation remains pending.

[View the full gallery](docs/GALERIA.md#feedback-do-estabelecimento).

## Customer retention — return reminders

**Business differentiator:** an enhancement requested by the barbershop to encourage timely repeat visits, rather than sending generic periodic alarms.

Customers can select a **15-, 20- or 30-day** haircut frequency. The system tracks each customer chronologically per professional and considers only the most recent valid booking. A new booking, made before or after a reminder, makes the previous cycle ineligible. If a frequency is selected for the new booking, its scheduled date becomes the starting point for the next cycle. A new booking without a selected frequency starts a fixed milestone cycle: **15, 20, 25 and 30 days** after the scheduled date. Each milestone is eligible only on its calendar day in Fortaleza; no additional milestone is sent after day 30 until another valid booking. The retention dashboard also includes existing customers without a frequency, once per professional, and counts calendar days since the latest scheduled date up to today (Fortaleza time). Future bookings are identified separately; attendance and missing preferences are not inferred.

| Example (fictional data, 15-day frequency) | Result |
| --- | --- |
| Appointment scheduled for December 1 | First reminder eligible on December 16. |
| Customer books a new December 12 appointment on December 10 | The December 16 reminder is invalidated. |
| December 12 booking with a 15-day frequency | Next reminder eligible on December 27. |
| Customer does not book again | Reminders follow the selected interval without accumulating missed notifications. |

| Example (fictional data, no frequency) | Result |
| --- | --- |
| Latest valid appointment on December 1 | Reminders eligible on December 16, 21, 26 and 31. |
| New valid booking before the next milestone | Previous cycle becomes ineligible, even if the new appointment is in the future. |
| Provider already accepted the milestone or the date has passed | No repeat or accumulated missed reminders. |
| No new booking after day 30 | Milestone cycle ends. |

The action dashboard opens on **Today's actions**, prioritizing day-30/25/20/15 milestones and due selected-frequency reminders. Clickable filters cover today's exact milestones, the next 7 days, all customers, selected/no frequency, overdue reminders, future bookings and completed milestone cycles. Cards highlight elapsed days, the next milestone, remaining time, last provider acceptance and manual WhatsApp access. Future bookings are excluded from immediate actions but remain in the customer list. Selecting a frequency remains optional; alerts are internal to the assigned professional, with no automatic customer messages.

**Action dashboard — desktop (demo data)**

<p align="center"><img src="docs/screenshots/admin-fidelizacao-acao-desktop.png" alt="Retention dashboard with priorities, day-15/20/25/30 filters and fictional customers"></p>

**Day-25 filter — mobile (demo data)**

<p align="center"><img src="docs/screenshots/admin-fidelizacao-marco-mobile.png" alt="Mobile retention dashboard with day-25 filter and WhatsApp access"></p>

The cycle is individual: a new booking does not reset other customers' reminders. Canceled bookings are excluded; the assigned professional receives Web Push and decides whether to contact the customer. Booking history is not erased or rewritten.

Processing is configured to run daily at 08:00, 14:30 and 20:45 (Fortaleza time) via Cloudflare Workers Free, without requiring the dashboard to be open. Delivery depends on API availability, Web Push provider acceptance and the subscribed device; the first scheduled execution and physical receipt remain to be verified. No automatic customer messages are sent. This enhancement reuses the existing V10 attempt and acceptance timestamps, requires no new migration, does not backfill customer preferences and does not send missed past milestones.

[Business rules, tests and release conditions](docs/LEMBRETES_RETORNO.md). Recurring reminders, no-frequency milestones and the action dashboard are live.

## Digital loyalty card — 10 paid visits + 1 free haircut

**Live loyalty program:** each paid appointment confirmed by the assigned professional earns one stamp, regardless of the number of services in the booking. After 10 stamps, the customer may redeem the 11th haircut for free. Redemption consumes 10 stamps without earning another; no automatic financial discount is applied.

- **Customer experience:** after booking, the interface scrolls to the receipt and presents a personalized card with the customer's name, barbershop branding, progress and confirmed service history when card access is authorized. Without a valid credential, the card remains protected and prompts the customer to request a private link.
- **Individual or bulk attendance confirmation:** from the schedule dashboard, staff can select all eligible completed-time pending bookings on the selected date, deselect exceptions and confirm paid attendance through a single interface operation. Free redemptions and no-shows are recorded individually. Partial failures remain selected for review; each record is validated independently by the API.
- **WhatsApp image delivery:** the retention dashboard prepares a personalized PNG and a message containing the customer's progress. Compatible browsers copy the image and open the correct chat directly; staff paste and send it manually. Native sharing and PNG download remain available as fallbacks. No automatic messaging or paid messaging API is used.
- **Privacy and auditability:** card access uses a random 256-bit token, stored as a SHA-256 hash, with a 90-day validity and phone verification where applicable. Attendance corrections require an authorized ADMIN, the record version and a justification; previous and new values, actor and timestamp are recorded transactionally.

| Event | Loyalty card effect |
| --- | --- |
| Booking created or scheduled time elapsed without confirmation | No stamp |
| Paid attendance confirmed | +1 stamp |
| No-show recorded | No stamp |
| 10 paid visits confirmed | 1 reward available |
| 11th haircut redeemed | Consumes 10 stamps, no new stamp |
| Authorized correction | Balance recalculated according to the rules, with an audit trail |

The stamp-based loyalty program is independent of return reminders. Authorization, concurrency controls and idempotency prevent duplicate confirmations and out-of-scope bookings from generating improper credits. Historical bookings are not automatically treated as attended.

[Card business rules and operation](docs/cartao-fidelidade.md) · [Implementation and qualification (PR #14)](https://github.com/ltompson/alquimista-barbearia/pull/14)

### Loyalty card gallery

Actual screenshots from automated qualification, with fictional data and no real customer information.

**Digital card — personalized WhatsApp PNG (1200 × 882 px)**

<p align="center"><img src="docs/screenshots/fidelidade-cartao-whatsapp.png" alt="Alquimista loyalty card showing six confirmed stamps, ten paid visits and a free eleventh haircut"></p>

**Customer experience — personalized card after booking on mobile**

<p align="center"><img src="docs/screenshots/fidelidade-cartao-reserva-mobile.png" alt="New loyalty card personalized with the demonstration customer's name after booking"></p>

**Loyalty dashboard — progress, service history and direct WhatsApp delivery**

<p align="center"><img src="docs/screenshots/fidelidade-painel-envio-whatsapp.png" alt="Loyalty dashboard with six stamps, confirmed services and the copy image and open WhatsApp button"></p>

**Schedule — bulk attendance confirmation**

<p align="center"><img src="docs/screenshots/fidelidade-confirmacao-lote.png" alt="Select all eligible appointments, deselect exceptions and confirm selected appointments"></p>

## Engineering highlights

| Challenge | Implemented solution |
| --- | --- |
| Concurrent bookings | Per-professional pessimistic locking and availability revalidation within the booking transaction. |
| Variable service durations | Five-minute start grid, interval-based availability and duration snapshots to preserve history. |
| Data isolation | Server-side role and professional-scope checks; individual schedules, catalogs, blocks and exceptions. Global customer records are restricted to maintenance. |
| Staff communication | Asynchronous Web Push after commit, authorized recipients, VAPID and encrypted per-subscription payloads. Booking success does not depend on push delivery. |
| Customer retention | Optional 15-, 20- or 30-day haircut frequency; recurring reminders for selected frequencies and exact day-15/20/25/30 milestones without a frequency, with per-professional isolation, logical invalidation and persistent attempt tracking. |
| Auditable attendance and loyalty | Backend-calculated stamp balance, validated redemption, bulk confirmation with per-record validation, audited corrections and private card access. |
| Resource-constrained hosting | Qualified GraalVM Native Image pinned by digest; connection pool sized for the establishment's workload. |

Rescheduling cancels the original appointment and creates the new one atomically. Catalog changes do not retroactively alter bookings. The frontend handles transient failures without automatically resending writes.

## Staff dashboard

Staff manage schedules, service catalogs and individual professional availability. The screens illustrate authentication, data management, business rules and notifications.

**Staff login**

<p align="center"><img src="docs/screenshots/login-admin-escuro-mobile-ouro.png" alt="Staff login"></p>

**Mobile schedule**

<p align="center"><img src="docs/screenshots/admin-agendamentos-escuro-390-ouro.png" alt="Mobile schedule"></p>

**Staff dashboard**

<p align="center"><img src="docs/screenshots/admin-agendamentos-escuro-1440-ouro.png" alt="Staff dashboard"></p>

**Service catalog**

<p align="center"><img src="docs/screenshots/admin-servicos-escuro-1440-ouro.png" alt="Service catalog"></p>

**Staff management**

<p align="center"><img src="docs/screenshots/admin-profissionais-escuro-1440-ouro.png" alt="Staff management"></p>

**Web Push notifications**

<p align="center"><img src="docs/screenshots/admin-notificacoes-escuro-1440-ouro.png" alt="Web Push notifications"></p>

**Schedule blocks**

<p align="center"><img src="docs/screenshots/admin-bloqueios-escuro-1440-ouro.png" alt="Schedule blocks"></p>

**Availability exceptions**

<p align="center"><img src="docs/screenshots/admin-liberacao-escuro-1440-ouro.png" alt="Availability exceptions"></p>

| Customers | Staff |
| --- | --- |
| Professional, service and available time selection | Individual schedules, cancellation and rescheduling |
| Confirmation, local receipt and calendar export | Individual catalog and ADMIN team management |
| Location, WhatsApp and smooth scrolling to customer details | Schedule blocks, exceptions and manual WhatsApp contact |
| Personalized loyalty card and protected access | Individual/bulk attendance confirmation, redemption and WhatsApp PNG delivery |
| Responsive layout and light/dark themes | Administrative PWA, notifications and account recovery |

[Full screenshot gallery, visual notification guide and establishment feedback](docs/GALERIA.md). Interface screenshots use demonstration data.

## Architecture and technology

```mermaid
flowchart LR
    C[Customer / staff] --> W[Angular SPA]
    W -->|HTTPS / REST| A[Spring Boot API]
    A -->|JPA / JDBC TLS| D[(PostgreSQL)]
    A -. Event after commit .-> P[Web Push]
    P --> S[Service Worker]
```

| Layer | Technology |
| --- | --- |
| Backend | Java 17 target, Spring Boot 4, Spring MVC, Spring Data JPA, Hibernate |
| Frontend | Angular 22, TypeScript, Angular Material, RxJS |
| Persistence | PostgreSQL, SQL migrations |
| Security | Spring Security, JWT, BCrypt, HTTPS and TLS verify-full |
| Quality | JUnit, Mockito, JaCoCo, Vitest, GitHub Actions |
| Infrastructure | Docker, GraalVM Native Image, GHCR, Render, Neon |

A layered monolith separates HTTP contracts, business rules and transactions from persistence. The SPA and API are deployed independently. Free hosting trades off cold starts and resource quotas against monthly cost. See the [architecture and relational model](docs/ARQUITETURA.md), [OpenAPI](docs/openapi.json) and [security notes](SECURITY.md) for details and limitations.

## Tests and quality

**Loyalty release qualification — December 27, 2026 (Fortaleza time)**

| Evidence | Result |
| --- | --- |
| Backend (JUnit, Mockito and isolated PostgreSQL) | 200 passed, 1 skipped, 0 failures |
| Frontend (Vitest) | 87 passed |
| Browser QA (Chromium) | Card and schedule at 320, 390, 768 and 1440 px; scrolling, bulk confirmation, partial failures, PNG and simulated WhatsApp redirect |
| GraalVM Native Image | Qualified with disposable PostgreSQL and TLS, including redemption rules, idempotency, authorization and corrections |
| Security audits | Frontend dependencies and native runtime approved |

[Java/Angular and browser QA pipeline](https://github.com/ltompson/alquimista-barbearia/actions/runs/52199599413) · [Native qualification](https://github.com/ltompson/alquimista-barbearia/actions/runs/52198471038)

Integration was tested using fictional data, without sending real customer messages. The release was deployed with a preventive Neon backup, no additional migration and no changes to real bookings.

**Previous qualification record**

| Evidence | Qualification recorded on December 4, 2026 |
| --- | ---: |
| Backend (JUnit, Mockito and PostgreSQL) | 178 passing tests |
| Frontend (Vitest) | 67 passing tests |
| Native image (API, persistence, authorization, Web Push and TLS) | 125 passing checks |
| Backend line coverage including integration | 74.49% |
| Frontend line coverage | 51.12% |

These are recorded qualification results, not live metrics. GitHub Actions runs tests and coverage on main and pull requests, with reports attached as artifacts. Dependabot proposes dependency updates for review.

[Release pipeline](https://github.com/ltompson/alquimista-barbearia/actions/runs/47351085168) · [Native qualification](https://github.com/ltompson/alquimista-barbearia/actions/runs/47349549661) · [All workflows](https://github.com/ltompson/alquimista-barbearia/actions)

## Run locally

Prerequisites: Git and Docker with Compose v2.

```bash
git clone https://github.com/ltompson/alquimista-barbearia.git
cd alquimista-barbearia
docker compose -f compose.demo.yml up -d --build
```

Open [http://127.0.0.1:8090/](http://127.0.0.1:8090/). The [local demo guide](docs/DEMO_LOCAL.md) explains fictional accounts, test commands and cleanup. This isolated environment does not connect to the commercial database. Do not create test bookings in production.

```bash
docker compose -f compose.demo.yml down
```

## Engineering documentation

- [Architecture and data model](docs/ARQUITETURA.md) · [API reference](docs/API.md) · [OpenAPI](docs/openapi.json)
- [Per-professional schedules and catalogs](docs/CATALOGO_E_AGENDA_POR_BARBEIRO.md)
- [Security and privacy](SECURITY.md) · [Account management](docs/CONTAS_E_RECUPERACAO.md)
- [Digital loyalty card: business rules, security and operation](docs/cartao-fidelidade.md)
- [Web Push](docs/WEB_PUSH.md) · [Return reminders](docs/LEMBRETES_RETORNO.md) · [Visual gallery](docs/GALERIA.md)
- [Local demo and tests](docs/DEMO_LOCAL.md) · [Native qualification](native/README.md) · [Deployment](docs/NEON_FREE_DEPLOY.md) · [Migrations](docs/migrations-proposta)

[License](LICENSE) · [Third-party notices](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt)
