# Alquimista Barbershop — Online Booking System

**Java · Spring Boot · Angular · PostgreSQL**

[![Quality checks](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml/badge.svg?branch=main)](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml)

Full-stack booking system built for a real barbershop in Teresina, Brazil, to organize appointments, prevent scheduling conflicts and simplify customer service. The application is deployed to production with public booking and individual staff dashboards.

**[Live application](https://alquimista-barbearia.onrender.com/)** · **[Watch the demo](https://youtu.be/Fw21hxwDbWc)** · [Português](README.md) · [API reference](docs/API.md) · [Customer retention](#customer-retention--return-reminders) · [Run locally](#run-locally)

## Video demo

<a href="https://youtu.be/Fw21hxwDbWc"><img src="https://i.ytimg.com/vi/Fw21hxwDbWc/hqdefault.jpg" width="560" alt="Watch the Alquimista Barbershop demo on YouTube"></a>

**[▶ Watch on YouTube — 4K · 1 min 11 s](https://youtu.be/Fw21hxwDbWc)**

Booking, confirmation, individual dashboards, desktop and mobile layouts, and light/dark themes. Recorded in an isolated local environment with fictional data and Portuguese captions.

## Public booking

Professional, service and available time selection with availability calculated from service duration. Responsive interface in light and dark themes.

<table>
<tr><th>Desktop — dark theme</th><th>Desktop — light theme</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/agendamento-escuro-desktop-ouro.png" width="460" alt="Desktop — dark theme"></td><td align="center" valign="top"><img src="docs/screenshots/agendamento-claro-desktop-ouro.png" width="460" alt="Desktop — light theme"></td></tr>
</table>

<table>
<tr><th>Mobile — dark theme</th><th>Mobile — light theme</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/agendamento-escuro-mobile-ouro.png" width="260" alt="Mobile — dark theme"></td><td align="center" valign="top"><img src="docs/screenshots/agendamento-claro-mobile-ouro.png" width="260" alt="Mobile — light theme"></td></tr>
</table>

## My contribution

I defined project requirements and priorities based on the barbershop's needs, including variable service durations, per-professional schedule isolation, and the mobile booking experience. I followed the system's development, reproduced usability issues, and validated adjustments to the interface and booking flows. Development, automated testing, and documentation received substantial assistance from AI tools.

## Establishment feedback

Feedback received via WhatsApp during the project handover to the barbershop.

<p align="center">
  <img src="docs/screenshots/depoimento-barbeiro.webp" width="400" alt="Barbershop feedback via WhatsApp, with private information redacted">
</p>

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

<p align="center"><img src="docs/screenshots/admin-fidelizacao-acao-desktop.png" width="900" alt="Retention dashboard with priorities, day-15/20/25/30 filters and fictional customers"></p>

**Day-25 filter — mobile (demo data)**

<p align="center"><img src="docs/screenshots/admin-fidelizacao-marco-mobile.png" width="340" alt="Mobile retention dashboard with day-25 filter and WhatsApp access"></p>

The cycle is individual: a new booking does not reset other customers' reminders. Canceled bookings are excluded; the assigned professional receives Web Push and decides whether to contact the customer. Booking history is not erased or rewritten.

Processing is configured to run daily at 08:00, 14:30 and 20:45 (Fortaleza time) via Cloudflare Workers Free, without requiring the dashboard to be open. Delivery depends on API availability, Web Push provider acceptance and the subscribed device; the first scheduled execution and physical receipt remain to be verified. No automatic customer messages are sent. This enhancement reuses the existing V10 attempt and acceptance timestamps, requires no new migration, does not backfill customer preferences and does not send missed past milestones.

[Business rules, tests and release conditions](docs/LEMBRETES_RETORNO.md). Recurring reminders, no-frequency milestones and the action dashboard are live.

## Engineering highlights

| Challenge | Implemented solution |
| --- | --- |
| Concurrent bookings | Per-professional pessimistic locking and availability revalidation within the booking transaction. |
| Variable service durations | Five-minute start grid, interval-based availability and duration snapshots to preserve history. |
| Data isolation | Server-side role and professional-scope checks; individual schedules, catalogs, blocks and exceptions. Global customer records are restricted to maintenance. |
| Staff communication | Asynchronous Web Push after commit, authorized recipients, VAPID and encrypted per-subscription payloads. Booking success does not depend on push delivery. |
| Customer retention | Optional 15-, 20- or 30-day haircut frequency; recurring reminders for selected frequencies and exact day-15/20/25/30 milestones without a frequency, with per-professional isolation, logical invalidation and persistent attempt tracking. |
| Resource-constrained hosting | Qualified GraalVM Native Image pinned by digest; connection pool sized for the establishment's workload. |

Rescheduling cancels the original appointment and creates the new one atomically. Catalog changes do not retroactively alter bookings. The frontend handles transient failures without automatically resending writes.

## Staff dashboard

Staff manage schedules, service catalogs and individual professional availability. The screens illustrate authentication, data management, business rules and notifications.

<table>
<tr><th>Staff login</th><th>Mobile schedule</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/login-admin-escuro-mobile-ouro.png" width="260" alt="Staff login"></td><td align="center" valign="top"><img src="docs/screenshots/admin-agendamentos-escuro-390-ouro.png" width="260" alt="Mobile schedule"></td></tr>
</table>

<table>
<tr><th>Staff dashboard</th><th>Service catalog</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/admin-agendamentos-escuro-1440-ouro.png" width="460" alt="Staff dashboard"></td><td align="center" valign="top"><img src="docs/screenshots/admin-servicos-escuro-1440-ouro.png" width="460" alt="Service catalog"></td></tr>
</table>

<table>
<tr><th>Staff management</th><th>Web Push notifications</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/admin-profissionais-escuro-1440-ouro.png" width="460" alt="Staff management"></td><td align="center" valign="top"><img src="docs/screenshots/admin-notificacoes-escuro-1440-ouro.png" width="460" alt="Web Push notifications"></td></tr>
</table>

<table>
<tr><th>Schedule blocks</th><th>Availability exceptions</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/admin-bloqueios-escuro-1440-ouro.png" width="460" alt="Schedule blocks"></td><td align="center" valign="top"><img src="docs/screenshots/admin-liberacao-escuro-1440-ouro.png" width="460" alt="Availability exceptions"></td></tr>
</table>

| Customers | Staff |
| --- | --- |
| Professional, service and available time selection | Individual schedules, cancellation and rescheduling |
| Confirmation, local receipt and calendar export | Individual catalog and ADMIN team management |
| Location, WhatsApp and smooth scrolling to customer details | Schedule blocks, exceptions and manual WhatsApp contact |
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
- [Web Push](docs/WEB_PUSH.md) · [Return reminders](docs/LEMBRETES_RETORNO.md) · [Visual gallery](docs/GALERIA.md)
- [Local demo and tests](docs/DEMO_LOCAL.md) · [Native qualification](native/README.md) · [Deployment](docs/NEON_FREE_DEPLOY.md) · [Migrations](docs/migrations-proposta)

[License](LICENSE) · [Third-party notices](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt)
