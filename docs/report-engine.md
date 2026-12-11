# Report-Engine

## Überblick

Die Report-Engine ist die zentrale Stelle für alle Auswertungen. Statt für jede Fragestellung („Umsatz pro Woche“, „Fahrten pro Pauschaltyp“, „Schichten pro Fahrer“ …) eine eigene Query, Service-Methode und einen eigenen Endpunkt zu bauen, wird eine Auswertung als **Datenobjekt** beschrieben:

> **Kennzahlen** (was wird gezählt oder summiert) × **Dimensionen** (wonach wird gruppiert) × **Filter** (welche Daten)

Die Engine übersetzt diese Beschreibung in **eine** SQL-Abfrage und liefert ein Ergebnis, das immer gleich aufgebaut ist. Das Dashboard, gespeicherte Reports, Exporte und später Kosten und DB1/DB2 bauen alle auf der Engine auf.

## Getroffene Entscheidungen

| Thema | Entscheidung | Begründung |
|---|---|---|
| Architektur | Semantische Schicht (Kennzahl × Dimension) statt fest codierter Auswertungen | Viele Kombinationen, neue Anforderungen = neuer Enum-Wert |
| Abfrage-Technik | **jOOQ**, nur lesend, nur im Report-Modul. JPA bleibt für alles andere | Dynamisches SQL und volle Postgres-Features (später für DB1/DB2) |
| Mandantentrennung | Zentral im QueryBuilder. Row-Level Security (RLS) kommt später als zweite Schicht | `@TenantId` greift bei jOOQ nicht |
| Berechnung | Live in Postgres, keine vorberechneten Tabellen | Pro Mandant etwa 300k Einträge pro Jahr, mit Index unkritisch. Summentabellen erst, wenn es messbar langsam wird |
| jOOQ-Codegen | Maven-Profil `jooq-codegen` (Testcontainers + Liquibase). Der generierte Code wird **eingecheckt** | Der Docker-Build braucht keine DB und kein Docker-in-Docker |
| Bestehende Endpunkte | `/reports/revenue` und `/reports/dashboard` bleiben vorerst unverändert | Das Frontend nutzt sie. Die Migration ist ein eigener Schritt |

## Aufbau

```
GET /reports/query?metrics=REVENUE,TRIP_COUNT&dimensions=WEEK,CAR&dateFrom=..&dateTo=..&carId=..
  │
  ▼
ReportController            Parameter → ReportQuery
  │
  ▼
ReportEngine.run(query)     @Transactional(readOnly = true)
  ├─ ReportQueryValidator   Regeln prüfen → BadRequestException (400)
  ├─ ReportQueryBuilder     jOOQ-SQL bauen (Zeilen + Summen)
  ├─ ausführen
  └─ DimensionLabelResolver IDs → Namen
  │
  ▼
ReportResult (JSON)
```

Paket: `modules/report/engine/`

| Klasse | Verantwortung |
|---|---|
| `ReportMetric` | Enum. Jeder Wert liefert seinen jOOQ-Aggregat-Ausdruck |
| `ReportDimension` | Enum. Jeder Wert liefert seinen Gruppierungsausdruck |
| `ReportFilter` | Record: Zeitraum (Pflicht) und optionale Filter |
| `ReportQuery` | Record: `metrics`, `dimensions`, `filter` |
| `ReportQueryValidator` | Prüft die Anfrage, wirft `BadRequestException` |
| `ReportQueryBuilder` | **Einzige** Klasse, die SQL baut. Enthält die Basisabfrage inklusive Mandantenbedingung |
| `DimensionLabelResolver` | Löst die IDs aus dem Ergebnis in Namen auf (Batch-Abfrage pro Dimension) |
| `ReportEngine` | Ruft Validieren, Bauen, Ausführen, Labels und Ergebnis nacheinander auf |
| `ReportResult` | Antwort-DTO: Dimensionen, Kennzahlen, Zeilen, Summen |

### Datenbasis (v1)

```sql
FROM shift_revenue_entries e
JOIN shifts s ON e.shift_id = s.id
LEFT JOIN flat_rate_types f ON e.flat_rate_type_id = f.id
WHERE s.tenant_id = :tenant AND e.tenant_id = :tenant
  AND s.status = 'APPROVED'
  AND s.shift_start BETWEEN :dateFrom 00:00 AND :dateTo 23:59:59.999
  -- + optionale Filter
```

Die Granularität ist ein **Umsatzeintrag**.

### Kennzahlen

| Kennzahl | Ausdruck |
|---|---|
| `REVENUE` | `sum(e.revenue)` |
| `TRIP_COUNT` | `sum(coalesce(e.trip_count, 1))` |
| `SHIFT_COUNT` | `count(distinct s.id)` |
| `REVENUE_PER_TRIP` | `sum(e.revenue) / nullif(sum(coalesce(e.trip_count, 1)), 0)` |
| `REVENUE_PER_SHIFT` | `sum(e.revenue) / nullif(count(distinct s.id), 0)` |

### Dimensionen

| Dimension | Ausdruck | Wert in der Antwort |
|---|---|---|
| `DAY` / `WEEK` / `MONTH` / `YEAR` | `date_trunc('<unit>', s.shift_start)::date` | Startdatum des Zeitraums (Woche = Montag) |
| `DRIVER` | `s.driver_id` | `{ id, label: "Vorname Nachname" }` |
| `CAR` | `s.car_id` | `{ id, label: Kennzeichen }` |
| `FLAT_RATE_TYPE` | `f.flat_rate_code` | `{ code, label: Name der aktuellen Version }` |
| `ENTRY_CATEGORY` | `e.entry_category` | `"REGULAR"`, `"FLAT_RATE"`, … |

### Filter

`dateFrom`, `dateTo` (Pflicht), `driverId`, `carId`, `flatRateTypeId`, `entryCategory`, `remunerationModel`. Die Logik orientiert sich an `ShiftSettlementRepository.findSettlementsForReport`.

### Antwort

```json
{
  "dimensions": ["WEEK", "CAR"],
  "metrics": ["REVENUE", "TRIP_COUNT"],
  "rows": [
    { "keys":   { "WEEK": "2026-12-07", "CAR": { "id": 3, "label": "W-1234" } },
      "values": { "REVENUE": 1840.50, "TRIP_COUNT": 62 } }
  ],
  "totals": { "REVENUE": 7310.00, "TRIP_COUNT": 241 }
}
```

## Regeln

**Mandantentrennung**
- Die Mandantenbedingung steht nur in der Basisabfrage des `ReportQueryBuilder`, und es gibt keinen anderen Weg, im Report-Modul SQL zu bauen.
- Kennzahlen und Dimensionen liefern nur Ausdrücke (`Field`s), niemals eigene `FROM`- oder `WHERE`-Teile.
- Der Mandant kommt ausschließlich aus `TenantContextHolder`, niemals aus einem Request-Parameter.
- Ist der Mandant `null` oder `0`, wird eine Exception geworfen. Es gibt keine Abfrage ohne Filter.
- Auch der `DimensionLabelResolver` filtert nach `tenant_id`.

**Fachlich**
- Es zählen nur Schichten mit Status `APPROVED`.
- Eine Fahrt wird als `coalesce(trip_count, 1)` gezählt: ein REGULAR-Eintrag ist eine Fahrt, ein FLAT_RATE-Eintrag sind `trip_count` Fahrten.
- Pauschaltypen werden nach `flat_rate_code` gruppiert, damit alle Preisversionen zusammenfallen. Als Label dient der Name der Version mit `is_current = true`.
- REGULAR-Einträge erscheinen bei `FLAT_RATE_TYPE` als Gruppe mit dem Wert `null`.
- Die Filter `entryCategory` und `flatRateTypeId` wirken auf die **Einträge**, nicht auf die ganze Schicht (anders als bei `/reports/revenue`).
- Kennzahlen auf Schichtebene (Fahrer- und Firmenanteil, km) gehören **nicht** in diese Datenbasis: Durch den Join mit den Einträgen würden sie mehrfach gezählt.
- `WEEKLY` wird vorerst nicht gesondert behandelt.

**Validierung**
- Mindestens 1 Kennzahl, höchstens 2 Dimensionen, keine Duplikate.
- Höchstens 1 Zeitdimension.
- `dateFrom ≤ dateTo`, der Zeitraum ist höchstens 5 Jahre lang.

**Technik**
- jOOQ wird nur lesend und nur in `modules/report/engine/` verwendet.
- Alle Lesezugriffe laufen in `@Transactional(readOnly = true)`. Das ist später für RLS nötig.
- jOOQ verwendet dieselbe DataSource und dieselben Transaktionen wie JPA (über `spring-boot-starter-jooq`), ohne eigenes Verbindungshandling.
- Nach jeder Schema-Änderung den Code neu generieren: `./mvnw -Pjooq-codegen generate-sources`. Dafür muss Docker laufen (Testcontainers-Postgres, Liquibase spielt den Changelog ein).
- Für welche Tabellen Code generiert wird, steht in `<includes>` im Profil `jooq-codegen` der `pom.xml`. Kommt eine Tabelle dazu: dort eine Zeile ergänzen, neu generieren, Diff committen.
- Der generierte Code liegt im eigenen Quellordner `src/generated/java` (Paket `com.markokosic.minicrm.jooq`) und wird eingecheckt. Er wird beim Generieren komplett überschrieben, dort nichts von Hand ändern. Er ist von der Coverage ausgenommen und auf GitHub als generiert markiert.
- Alle Versionen (jOOQ, Liquibase, Testcontainers, Postgres-Treiber) gibt Spring Boot vor. Das Codegen-Plugin wird über seine Plugin-Dependencies auf dieselben Versionen gesetzt, damit Generieren und Laufzeit identisch sind. Keine Versionen von Hand überschreiben.
- Lücken in der Zeitreihe füllt v1 nicht auf, das macht das Frontend.

## Nicht in v1

- Kennzahlen auf Schichtebene: `DRIVER_SHARE`, `COMPANY_SHARE`, km aus dem Kilometerstand. Sie brauchen eine zweite Datenbasis (`grain`).
- Dashboard-Modul auf Basis der Engine
- Umstellung von `/reports/revenue` und `/reports/dashboard` auf die Engine
- Gespeicherte Reports, Export
- Kosten, DB1/DB2
- Row-Level Security

## ToDo

- [x] `pom.xml`: `spring-boot-starter-jooq`, Testcontainers (test scope), Profil `jooq-codegen`
- [x] jOOQ-Code generieren und einchecken. Die Tabellen dafür: `shifts`, `shift_revenue_entries`, `flat_rate_types`, `drivers`, `cars`, `shift_applied_remuneration_configs`, `driver_remuneration_configs`
- [ ] Liquibase: Index `shifts(tenant_id, status, shift_start)` und `shift_revenue_entries(shift_id)` (vorher prüfen, ob sie schon existieren)
- [ ] `ReportMetric`, `ReportDimension`, `ReportFilter`, `ReportQuery`
- [ ] `ReportQueryValidator` + Unit-Tests
- [ ] `ReportQueryBuilder` (Basisabfrage mit Mandant, Zeilen, Summen)
- [ ] `DimensionLabelResolver`
- [ ] `ReportEngine`, `ReportResult`
- [ ] `GET /reports/query` im `ReportController`, OpenAPI-Doku, i18n-Meldungen
- [ ] Integrationstest mit Testcontainers: Summen, jede Dimension, Kombination, Filter, Pauschaltyp-Versionen, nicht genehmigte Schichten, **Mandantentrennung**, fehlender Mandant
- [ ] Gegenprobe: `/reports/query?metrics=REVENUE` = `totalRevenue` von `/reports/revenue`
- [ ] `requests/report-query.http` mit den Beispielen aus der Kundenanfrage
