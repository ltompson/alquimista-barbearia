# Alquimista Barbershop — Online Booking System

**Java · Spring Boot · Angular · PostgreSQL**

[![Quality checks](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml/badge.svg?branch=main)](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml)

Full-stack booking system built for a real barbershop in Teresina, Brazil, to organize appointments, prevent scheduling conflicts and simplify customer service. The application is deployed to production with public booking and individual staff dashboards.

**[Live application](https://alquimista-barbearia.onrender.com/)** · **[Watch the demo](https://youtu.be/Fw21hxwDbWc)** · [Português](README.md) · [API reference](docs/API.md) · [Run locally](#run-locally)

## Video demo

<a href="https://youtu.be/Fw21hxwDbWc"><img src="https://i.ytimg.com/vi/Fw21hxwDbWc/hqdefault.jpg" width="560" alt="Watch the Alquimista Barbershop demo on YouTube"></a>

**[▶ Watch on YouTube — 4K · 1 min 11 s](https://youtu.be/Fw21hxwDbWc)**

Booking, confirmation, individual dashboards, desktop and mobile layouts, and light/dark themes. Recorded in an isolated local environment with fictional data and Portuguese captions.

## My contribution

I defined project requirements and priorities based on the barbershop's needs, including variable service durations, per-professional schedule isolation, and the mobile booking experience. I followed the system's development, reproduced usability issues, and validated adjustments to the interface and booking flows. Development, automated testing, and documentation received substantial assistance from AI tools.

**[Feedback from the establishment](docs/GALERIA.md#feedback-do-estabelecimento)**

## Engineering highlights

| Challenge | Implemented solution |
| --- | --- |
| Concurrent bookings | Per-professional pessimistic locking and availability revalidation within the booking transaction. |
| Variable service durations | Five-minute start grid, interval-based availability and duration snapshots to preserve history. |
| Data isolation | Server-side role and professional-scope checks; individual schedules, catalogs, blocks and exceptions. Global customer records are restricted to maintenance. |
| Staff communication | Asynchronous Web Push after commit, authorized recipients, VAPID and encrypted per-subscription payloads. Booking success does not depend on push delivery. |
| Resource-constrained hosting | Qualified GraalVM Native Image pinned by digest; connection pool sized for the establishment's workload. |

Rescheduling cancels the original appointment and creates the new one atomically. Catalog changes do not retroactively alter bookings. The frontend handles transient failures without automatically resending writes.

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

## Interface and features

<table>
<tr><th>Public booking</th><th>Staff dashboard</th></tr>
<tr><td><img src="docs/screenshots/agendamento-escuro-desktop-ouro.png" width="460" alt="Desktop booking"></td><td><img src="docs/screenshots/admin-agendamentos-escuro-1440-ouro.png" width="460" alt="Desktop schedule"></td></tr>
<tr><td align="center"><img src="docs/screenshots/agendamento-claro-mobile-ouro.png" width="260" alt="Mobile booking, light theme"></td><td align="center"><img src="docs/screenshots/admin-agendamentos-escuro-390-ouro.png" width="260" alt="Mobile schedule, dark theme"></td></tr>
</table>

| Customers | Staff |
| --- | --- |
| Professional, service and available time selection | Individual schedules, cancellation and rescheduling |
| Confirmation, local receipt and calendar export | Individual catalog and ADMIN team management |
| Location, WhatsApp and smooth scrolling to customer details | Schedule blocks, exceptions and manual WhatsApp contact |
| Responsive layout and light/dark themes | Administrative PWA, notifications and account recovery |

[Full screenshot gallery, visual notification guide and establishment feedback](docs/GALERIA.md). Interface screenshots use demonstration data.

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
- [Web Push](docs/WEB_PUSH.md) · [Visual gallery](docs/GALERIA.md)
- [Local demo and tests](docs/DEMO_LOCAL.md) · [Native qualification](native/README.md) · [Deployment](docs/NEON_FREE_DEPLOY.md) · [Migrations](docs/migrations-proposta)

[License](LICENSE) · [Third-party notices](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt)
