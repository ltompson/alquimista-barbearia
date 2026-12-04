# Alquimista Barbershop — Online Booking

[Português](README.md) · [Live application](https://alquimista-barbearia.onrender.com/) · [Local demo](docs/DEMO_LOCAL.md) · [OpenAPI contract](docs/openapi.json)

A full-stack booking system built for a real barbershop in Teresina, Brazil. Customers select a professional, service and available time; the team manages schedules, service catalogs and exceptions. The public application is deployed to production. No usage volume is claimed.

<table>
<tr><td><img src="docs/screenshots/agendamento-escuro-desktop-ouro.png" width="460" alt="Booking interface"></td><td><img src="docs/screenshots/admin-agendamentos-escuro-1440-ouro.png" width="460" alt="Administrative dashboard"></td></tr>
</table>

## Video demo

[![Alquimista Barbershop demo — watch on YouTube](https://i.ytimg.com/vi/F7TfkO9iWEE/hqdefault.jpg)](https://youtu.be/F7TfkO9iWEE)

**[▶ Watch on YouTube — 1 min 12 s](https://youtu.be/F7TfkO9iWEE)**

Booking, confirmation, individual dashboard and responsive desktop/mobile layouts in light and dark themes. Local demo with fictional data and Portuguese captions.

## Key features

- Duration-aware scheduling, five-minute start grid, business hours and schedule exceptions.
- Pessimistic locking and transactional revalidation to prevent overlapping reservations.
- Individual schedules, service catalogs and role-based access for each professional.
- Responsive Angular interface, dark/light themes and smooth scrolling to customer details.
- Browser-local booking receipt and calendar export; manual WhatsApp contact.
- Web Push for authorized devices, with per-professional recipient scope.
- Password recovery and session invalidation.

## Architecture

| Layer | Technology |
| --- | --- |
| API | Java 17 target, Spring Boot 4, Spring Security, Spring Data JPA |
| Frontend | Angular 22, TypeScript, Angular Material, RxJS |
| Database | PostgreSQL |
| Authentication | JWT, BCrypt |
| Quality | JUnit, Mockito, JaCoCo, Vitest, GitHub Actions |
| Deployment | Docker, GraalVM Native Image, Render, Neon |

The layered monolith separates HTTP contracts, business rules and persistence. A native API image is promoted by immutable digest after qualification. The free hosting choice trades off cold starts and resource quotas against monthly cost.

## Run a local demo

With Docker Compose v2:

```sh
docker compose -f compose.demo.yml up -d --build
```

Open http://127.0.0.1:8090/ and follow the [demo guide](docs/DEMO_LOCAL.md) for fictional local accounts. This isolated environment does not connect to the commercial database. Do not deploy the demo configuration publicly.

```sh
docker compose -f compose.demo.yml down
```

## Engineering documentation

- [Architecture and data model](docs/ARQUITETURA.md)
- [API reference](docs/API.md)
- [Per-professional catalog and schedule](docs/CATALOGO_E_AGENDA_POR_BARBEIRO.md)
- [Native image qualification](native/README.md)
- [Security and privacy](SECURITY.md)

The main [Portuguese README](README.md) contains the full visual walkthrough and implementation details. Screenshots with demonstration data are labeled in the documentation.

[License](LICENSE)
