# Fahrten statt Umsatzeinträge: `shift_revenue_entries` → `shift_trips`

Übergabe-Notiz (Stand 2026-12-11). Fasst zusammen, warum die Umsatzeinträge vor der Report-Engine aufgeräumt werden, wie das Zielmodell aussieht und was das für Backend und Frontend bedeutet.

## Ausgangslage

Bei der Report-Engine (`docs/report-engine.md`) hat der Code-Review gezeigt, dass `TRIP_COUNT` falsch zählt. Die Formel `coalesce(trip_count, 1)` muss raten, weil die Einträge keine eindeutigen Regeln haben. Die Ursache liegt im Modell der Umsatzeinträge, nicht in der Engine.

`entry_category` (`REGULAR`, `FLAT_RATE`, `WEEKLY`) stammt aus der alten Logik, in der die Kategorie festlegte, *woher der Umsatz kommt bzw. wie abgerechnet wird*. Heute steckt die Abrechnung in den Vergütungs-Configs der Schicht (`shift_applied_remuneration_configs`). Seitdem sind beliebige Kombinationen möglich, und die Kategorie hat keine eigene Bedeutung mehr.

### Befunde
1. **Keine Regeln pro Kategorie.** `ShiftService` akzeptiert jede Kombination, z. B. `FLAT_RATE` ohne `tripCount` oder `REGULAR` mit `tripCount`. In der DB gibt es keinen Constraint.
2. **`WEEKLY` ist nur halb entfernt.** Changeset 15 hat alle `WEEKLY`-Einträge gelöscht, die Miete liegt jetzt in `shifts.weekly_driver_rent`. Trotzdem gibt es noch Reste:
   - `ShiftEntryCategory.WEEKLY`
   - die Umsatzoption in `DriverService.getRevenueOptionsForDriver`
   - im Frontend `toUpdateShiftRequest`, das `WEEKLY`-Einträge erneut mitschickt
3. **Daten in der Dev-DB:** 222 `REGULAR`-Einträge (alle ohne `trip_count`), 19 `FLAT_RATE`-Einträge (alle mit `trip_count`). Davon haben **14 keine `flat_rate_type_id`**, vermutlich aus der Migration 07. Das Frontend blendet außerdem `REGULAR`-Einträge mit Umsatz 0 aus (`isEmptyRevenueEntry`). Auch das deutet auf Altlasten hin. Prod muss genauso geprüft werden.

## Fachliches Zielbild (vom User festgelegt)

- Eine **Schicht** hat mehrere **Fahrten**.
- **Jede Fahrt ist eine Zeile.** Später bekommt die Fahrt weitere Informationen.
- Eine Fahrt hat einen **Umsatz**. Künftig wird nach **Zahlungsart** getrennt (Bar / Bankomat).
- Eine Fahrt kann eine **Pauschalfahrt** sein.
- Die **Fahrtenanzahl wird nicht gespeichert**. Sie ergibt sich aus der Zahl der Fahrten (Zeilen).

## Zielmodell (Datenbank)

Tabelle **`shift_trips`** (bisher `shift_revenue_entries`), Entity **`ShiftTrip`** (bisher `ShiftRevenueEntry`). Eine Zeile = eine Fahrt:

| Spalte | Bedeutung |
|---|---|
| `id`, `tenant_id`, `shift_id` | wie bisher |
| `revenue` | Umsatz dieser Fahrt. Bei Pauschalfahrten ist das der zum Zeitpunkt gültige Preis (Snapshot). |
| `flat_rate_type_id` | gesetzt = Pauschalfahrt, leer = Taxameter-Fahrt |
| *(später)* `payment_method` | `CASH` / `CARD` |
| *(später)* weitere Fahrt-Infos | z. B. Uhrzeit, Start/Ziel |

**Entfällt:**
- `entry_category`: Ob es eine Pauschalfahrt ist, ergibt sich aus `flat_rate_type_id`. Im Code genügt `isFlatRate()` an der Entity.
- `trip_count`: abgeleitet über `count(*)`.
- `price_per_trip`: Bei einer Fahrt ist der Preis gleich `revenue`.
- `WEEKLY`: komplett.

**Regeln:** `revenue > 0`. Ein Pauschaltyp muss für die Schicht erlaubt sein (`shift.findAllowedFlatRateType`, wie heute).

### Abgeleitete Fahrtenanzahl
- Report-Engine: `TRIP_COUNT = count(*)`, Pauschalfahrten = `count(*) filter (where flat_rate_type_id is not null)`.
- Schicht-Antwort (`ShiftResponseDTO`) und Abrechnung: Wo eine Fahrtenanzahl gebraucht wird, wird sie aus der Liste der Fahrten berechnet und nicht gespeichert.

## Frontend (web-angular): Bedienung bleibt gleich

Die aktive App ist `web-angular` (`features/shifts`). Die Erfassung bleibt **unverändert einfach**, nur das Mapping im Hintergrund ändert sich:

| UI (bleibt) | heute gesendet | neu gesendet |
|---|---|---|
| **Taxameter-Fahrten** (`cash-rides`): Betrag eingeben → „Hinzufügen“, Liste von Beträgen | 1 `REGULAR`-Eintrag pro Betrag | 1 Fahrt pro Betrag (ändert sich kaum) |
| **Pauschalen** (`flat-rate-counter`): pro Typ Zähler −5 / −1 / +1 / +5, ggf. Preis | 1 `FLAT_RATE`-Eintrag mit `tripCount = n` | **n Fahrten** mit `flatRateTypeId` und `revenue = Preis` |

Anpassungen in `data/shift.schema.ts` und `data/revenue-setup.ts`:
- `FlatRateCountFormModel.entryId: number | null` wird zu **`entryIds: number[]`** (die IDs der bestehenden Fahrten dieses Typs).
- **Laden** (`toShiftFormModel` / `toFlatRateOptions`): Fahrten nach `flatRateTypeId` gruppieren. `count` = Anzahl, `price` = `revenue` der ersten Fahrt.
- **Speichern** (`toRevenueEntries`): pro Typ `count` Fahrten erzeugen. Die ersten nehmen die vorhandenen `entryIds` wieder auf, der Rest bekommt keine ID (neu). Wird der Zähler verringert, fallen die überzähligen IDs weg, und das Backend löscht sie über den bestehenden Sync (`deleteRemovedRevenueEntries`).
- `shift-detail-view.ts`: Anzeige pro Pauschaltyp = Anzahl der Fahrten statt `tripCount`.
- `toUpdateShiftRequest`: den `WEEKLY`-Rest entfernen. `isEmptyRevenueEntry` entfällt, sobald die Daten bereinigt sind.
- Die API-Clients (`core/api/generated…`) über OpenAPI neu generieren.
- Die Zusammenfassung (`summarizeRevenue`: `cashRideCount`, `flatRateCount`) funktioniert weiter wie bisher.

Die alte React-App (`web/`) und `mobile/` werden nicht mehr verwendet und **nicht angepasst**.

## Backend: betroffener Code

- Shift: `model/ShiftRevenueEntry`, `model/ShiftEntryCategory` (entfällt), `model/Shift`, `service/ShiftService` (`buildNewRevenueEntry`, `updateExistingRevenueEntry`, `calculateEffectiveRevenue`), `service/ShiftSettlementCalculator`, `ShiftRevenueEntryMapper`, `repository/ShiftSettlementRepository`, DTOs `Create…/Update…RevenueEntryRequestDTO` und `ShiftRevenueEntryResponseDTO`
- Vergütung: `remuneration/RemunerationConfigResolver` und `driver/model/Driver.getRemunerationConfigForEntry(category, flatRateType)`. Sie wählen die Config heute anhand der Kategorie, künftig anhand von `isFlatRate()` bzw. dem Pauschaltyp.
- Fahrer: `driver/service/DriverService.getRevenueOptionsForDriver`, `DriverRevenueOptionDTO` (`WEEKLY` raus, Kategorie ggf. raus)
- Alte Reports: `report/ReportService`, `RevenueReportFilter`, `ReportController` (Filter `entryCategory` → „nur Pauschalen / nur Taxameter“)

## Migration (Liquibase)

1. **Prüfen** (Prod-Kopie): Einträge pro Kategorie, `FLAT_RATE` ohne Pauschaltyp, `REGULAR` mit Umsatz 0, Verteilung von `trip_count`.
2. **Bereinigen:** `REGULAR` mit Umsatz 0 löschen. `FLAT_RATE` ohne Pauschaltyp bekommt den Typ „Pauschale (alt)“ (siehe Entscheidungen).
3. **Sammelzeilen aufteilen:** Jede `FLAT_RATE`-Zeile mit `trip_count = n` wird zu n Zeilen mit `revenue = price_per_trip`, z. B. per `generate_series`. Wenn `price_per_trip` fehlt, dann `revenue / n`. Die Summe pro Schicht muss vorher und nachher gleich sein.
4. **Spalten entfernen:** `entry_category`, `trip_count`, `price_per_trip`. Danach `CHECK (revenue > 0)`.
5. **Umbenennen:** `shift_revenue_entries` → `shift_trips` (inkl. Indizes und Fremdschlüssel). Danach den jOOQ-Code neu generieren (`<includes>` in der `pom.xml` anpassen).

## Risiken

- **Abrechnung:** `ShiftSettlementCalculator` und `RemunerationConfigResolver` hängen an der Kategorie. Vor und nach dem Umbau müssen für alle Schichten dieselben Abrechnungen herauskommen (Test und Vergleich auf einer Prod-Kopie).
- **Breaking Change in der API:** Felder fallen weg, deshalb Backend und Frontend gemeinsam deployen.
- Die Migration läuft auf Produktivdaten, vorher ein Backup machen.

## Entscheidungen

- Tabelle `shift_revenue_entries` → **`shift_trips`**, Entity → **`ShiftTrip`**.
- `web/` und `mobile/` werden nicht verwendet und nicht angepasst.
- Pauschalfahrten ohne Pauschaltyp bleiben **auf jeden Fall als Pauschalfahrten** erhalten. In der Dev-DB sind das 14 Einträge (Mandant 2, 05.–25.07.2026, 272 Fahrten, 1.033,60 €), vermutlich aus der Migration 07 und wahrscheinlich auch in Prod. Die Migration legt pro betroffenem Mandanten einen Pauschaltyp **„Pauschale (alt)“** an (Status `DISABLED`, damit er im Formular nicht erscheint) und hängt diese Fahrten daran. So gilt die Regel „Pauschalfahrt ⇔ Pauschaltyp gesetzt“ ohne Ausnahme.
- **Eine** Tabelle für Taxameter- und Pauschalfahrten, keine zwei getrennten Tabellen: Beides sind Fahrten mit denselben Eigenschaften, und Reports, Abrechnung und Formular arbeiten mit „allen Fahrten der Schicht“.

## Schritte (Vorschlag)

1. Prod-Daten prüfen (Kopie bzw. Dump).
2. `WEEKLY` entfernen (Enum, `DriverService`, Frontend `toUpdateShiftRequest`). Das ist klein und lässt sich einzeln committen.
3. Backend auf „eine Zeile = eine Fahrt“ umstellen: Entity, DTOs, `ShiftService`, Vergütungslogik, Liquibase-Migration. Abrechnungen vorher und nachher vergleichen.
4. Frontend-Mapping anpassen (Bedienung bleibt gleich), API-Clients neu generieren.
5. Später: `payment_method`, weitere Fahrt-Infos.

## Stand der Report-Engine (pausiert)

- Committet: jOOQ-Setup (`8cf37c6`), Backlog `docs/refactorings.md` (`a38508d`).
- **Nicht committet**, in `modules/report/engine/`: `ReportDataset` (`REVENUE_ENTRIES`), `ReportMetric` (`REVENUE`, `TRIP_COUNT`), `ReportDimension` (`MONTH`, Ausdruck hängt vom Dataset ab), `ReportFilter`, `ReportQuery` und ein leerer `ReportQueryService`. Dazu im `ReportController` der auskommentierte `/query`-Endpoint.
- Nach dem Umbau wird `TRIP_COUNT` zu `count(*)`.
- Danach geht es weiter mit dem `ReportQueryBuilder` für „Umsatz und Fahrten pro Monat“, siehe `docs/report-engine.md`.
