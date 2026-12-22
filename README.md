# Pharma Delivery API

![CI](https://github.com/Ilyasnightblid/pharma-delivery-api/actions/workflows/ci.yml/badge.svg)
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F)

REST API for **medicine delivery from neighbourhood pharmacies**: find a pharmacy that has the medicine
(including the on-duty *pharmacie de garde*), order it, have the prescription checked by the pharmacist,
and receive it from a nearby courier.

The idea comes from an everyday problem in Morocco: when you are sick at night or cannot move,
getting your medicine delivered is often not possible.

> Portfolio prototype with fictional data. Selling and delivering medicines is regulated
> (dispensing is reserved to pharmacies); a real service would need legal validation first.

## Order life cycle

```mermaid
stateDiagram-v2
    [*] --> AWAITING_PRESCRIPTION: prescription medicine
    [*] --> AWAITING_REVIEW: over the counter
    AWAITING_PRESCRIPTION --> AWAITING_REVIEW: patient uploads file
    AWAITING_REVIEW --> PREPARING: pharmacist accepts
    PREPARING --> READY_FOR_PICKUP
    READY_FOR_PICKUP --> ASSIGNED: closest courier
    ASSIGNED --> IN_DELIVERY: pickup
    IN_DELIVERY --> DELIVERED: 6-digit code
```

Orders can be cancelled (patient) or rejected (pharmacist) before they leave the pharmacy; reserved stock is returned.

## Engineering choices

| Problem | Solution |
|---|---|
| Two patients order the last box at the same time | Atomic `UPDATE ... WHERE quantity >= n` (tested with 20 concurrent orders) |
| One courier gets two orders | Atomic claim of the courier row |
| Two people act on the same order | Optimistic locking (`@Version`) and an explicit state machine |
| Delivered to the wrong person | 6-digit code known only by the patient, locked after 5 wrong tries |
| Insulin and other cold-chain products | Only couriers with a cool bag are assigned |
| Prescriptions are health data | Visible only to the pharmacist of that order, served `no-store`; type checked from the file signature |
| Seeing other people's orders | Ownership checked on every access, answers 404 |

## API overview

| Role | Endpoints |
|---|---|
| Public | `POST /api/auth/register`, `/login` · `GET /api/medicines` · `GET /api/pharmacies/nearby` · `GET /api/pharmacies/{id}/stock` |
| Patient | `POST/GET /api/orders` · `POST /api/orders/{id}/prescription` · `POST /api/orders/{id}/cancel` |
| Pharmacist | `/api/pharmacist/orders` (accept, reject, ready, prescription) · `/stock/{medicineId}` · `/on-duty` |
| Courier | `PUT /api/courier/status` · `/api/courier/orders/{id}/pickup` and `/deliver` |
| Admin | `/api/admin/pharmacies` · `/medicines` · `/couriers` · `/pharmacies/{id}/pharmacists` |

Errors use RFC 7807 problem details.

## Run it

Requires Java 17 and Maven. No database to install (in-memory H2):

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

Swagger UI: http://localhost:8080/swagger-ui.html

Demo accounts (`admin`, `patient`, `pharmacist`, `courier` `@demo.test`) use the local-only password
defined in [application-demo.yml](src/main/resources/application-demo.yml).

With PostgreSQL:

```bash
export DB_PASSWORD=choose-one
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=demo,postgres
```

Without the `demo` profile, `APP_JWT_SECRET` (32+ characters) is mandatory.

## Tests

```bash
mvn verify
```

- Unit tests: distance, delivery fee, order state machine, file type detection.
- Integration tests (MockMvc, real security and Flyway migrations): full delivery flow, code lock,
  stock return on cancel, concurrent orders, access control, nearby search.
- CI also starts the application against a real PostgreSQL.

## Limits and next steps

- No payment (cash on delivery assumed), notifications or live tracking.
- Nearby search filters in memory; PostGIS for larger volumes.
- Prescriptions are stored in the database without encryption at rest.
- No administrator bootstrap outside the demo profile, no rate limiting on login.
- Dispatch is immediate and greedy (closest courier), with no refusal or timeout.

## License

[MIT](LICENSE)
