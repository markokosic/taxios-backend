# Refactorings

Hier stehen bekannte Schwachstellen im Code und Datenmodell, die bewusst **noch nicht** behoben werden. Jeder Eintrag beschreibt das Problem, das Zielbild und den Zeitpunkt, ab dem sich der Umbau lohnt.

| # | Thema | Status | Priorität |
|---|---|---|---|
| 1 | Versionierung der Pauschaltypen | Offen | Mittel |
| 2 | E-Mail: Groß-/Kleinschreibung und Eindeutigkeit | Offen | Hoch |
| 3 | Migration auf Spring Boot 4.x | Offen | Mittel |

---

## 1. Versionierung der Pauschaltypen

### Problem in einem Satz
Ein Pauschaltyp hat keine eigene, stabile ID. Jede Änderung erzeugt eine neue Zeile mit neuer ID, und die Zusammengehörigkeit der Versionen hängt nur an der Textspalte `flat_rate_code`.

### Ist-Zustand
Tabelle `flat_rate_types`, pro Version eine Zeile:

| Spalte | Bedeutung |
|---|---|
| `id` | ID der **Version** |
| `flat_rate_code` | UUID, die alle Versionen eines Pauschaltyps verbindet (faktisch die Identität) |
| `name`, `default_price` | Werte dieser Version |
| `is_current`, `valid_from`, `valid_until` | Gültigkeit der Version |
| `status` | `ACTIVE` / `DISABLED` |

`FlatRateTypeService.updateFlatRateType(id, dto)` setzt die alte Version auf inaktiv und legt eine neue mit demselben Code an. Das passiert bei **jeder** Änderung, auch wenn nur der Name geändert wird.

**Verweise auf Pauschaltypen sind uneinheitlich:**

| Wo | Verweist auf |
|---|---|
| `shift_revenue_entries.flat_rate_type_id` | Version (ID) |
| `shift_allowed_flat_rate_types.flat_rate_type_id` | Version (ID) |
| `remuneration_flat_rate_configs.flat_rate_type_id` | Version (ID) |
| `remuneration_flat_rate_percentage_configs.flat_rate_type_id` | Version (ID) |
| `driver_allowed_flat_rate_types.flat_rate_code` | Typ (Code), **ohne Fremdschlüssel** |
| Report-Filter `flatRateTypeId` | Version (ID), wird per Unterabfrage auf den Code umgerechnet |

### Konkrete Schwachstellen
1. **Die Identität hat keine eigene Tabelle.** `flat_rate_code` ist nur Text. Die Datenbank kann nicht garantieren, dass ein Code in `driver_allowed_flat_rate_types` wirklich existiert.
2. **„ID“ bedeutet „Version“.** Wer „den Pauschaltyp“ meint, muss an jeder Stelle wissen, dass er über den Code gehen muss. Beispiele für diese Umwege:
   - `Driver.findFlatRateConfig` vergleicht nach ID **oder** Code.
   - `ShiftSettlementRepository.findSettlementsForReport` rechnet die ID per Unterabfrage auf den Code um.
3. **Vergütungskonfigurationen zeigen auf eine bestimmte Version.** Nach einer Preisänderung verweist die Konfiguration auf die alte Version, und die Zuordnung funktioniert nur noch über den Code-Vergleich.
4. **Die Eindeutigkeit von `is_current` ist nicht abgesichert.** Es gibt keinen Unique-Index „pro Mandant und Code höchstens eine aktuelle Version“. Wird `updateFlatRateType` mit der ID einer **alten** Version aufgerufen, entstehen vermutlich zwei aktuelle Versionen mit demselben Code. *(Noch zu prüfen.)*
5. **Deaktivieren betrifft nur eine Version.** `deactivateFlatRateType(id)` setzt den Status nur an der übergebenen Version. Wird eine alte ID übergeben, bleibt die aktuelle Version aktiv. *(Noch zu prüfen.)*

### Zielmodell
```
flat_rate_types           id, tenant_id, status                                      ← stabile Identität
flat_rate_type_versions   id, flat_rate_type_id (FK), name, default_price,
                          valid_from, valid_until, is_current
                          UNIQUE (flat_rate_type_id) WHERE is_current

shift_revenue_entries     flat_rate_type_id (FK)  + bestehender Snapshot price_per_trip / revenue
driver_allowed_*          flat_rate_type_id (FK)
shift_allowed_*           flat_rate_type_id (FK)
remuneration_*_configs    flat_rate_type_id (FK)
```
- „ID“ bedeutet überall den Pauschaltyp. Versionen braucht man nur noch für die Preis- und Namenshistorie.
- Umsatzeinträge brauchen keine Version, weil sie Preis und Umsatz selbst speichern. Falls die damals gültige Version trotzdem nachvollziehbar sein soll, kommt zusätzlich `flat_rate_type_version_id` dazu.
- Gruppieren und Filtern im Reporting laufen einfach über `flat_rate_type_id`.

### Migration (Skizze)
1. Neue Tabelle `flat_rate_types_new` mit einer Zeile pro `(tenant_id, flat_rate_code)`.
2. Die bestehende Tabelle wird zu `flat_rate_type_versions`, mit dem Fremdschlüssel auf die neue Identität (Mapping über `flat_rate_code`).
3. Alle verweisenden Tabellen bekommen die Typ-ID (Mapping Version → Code → Typ) und einen Fremdschlüssel.
4. Den Code anpassen: Entities, `FlatRateTypeService`, `Driver`, `Shift`, `RemunerationConfigResolver`, `ShiftSettlementCalculator`, Report-Queries.
5. API und Frontend umstellen. Die IDs ändern ihre Bedeutung (Version → Typ), das ist ein **Breaking Change**.
6. `flat_rate_code` zum Schluss entfernen oder als reines Anzeige- bzw. Import-Kürzel behalten.

### Risiken
- Das Modell berührt die **Abrechnungslogik**. Ein Fehler führt zu falschen Fahrerabrechnungen.
- Die Migration läuft auf Produktivdaten. Vorher ein Backup machen und auf einer Kopie der Produktiv-DB testen.
- Die IDs im Frontend ändern ihre Bedeutung.

### Absicherung vor dem Umbau
- Die Integrationstests der Report-Engine („Fahrten und Umsatz pro Pauschaltyp“) müssen vor und nach der Migration **dieselben Zahlen** liefern.
- Abrechnungstests für `ShiftSettlementCalculator` mit Pauschaltypen über mehrere Versionen hinweg.

### Warum nicht jetzt
- Funktional ist das Modell korrekt: Der Code ist eine vom System erzeugte, unveränderliche UUID und damit eine sichere Identität.
- Die Report-Engine kapselt die Abhängigkeit in der Dimension `FLAT_RATE_TYPE` und verwendet nach außen `flatRateCode`. Nach dem Umbau ändert sich dort nur eine Zeile.

### Wann umbauen (Auslöser)
- Das nächste Feature geht tief in die Pauschaltypen, etwa neue Vergütungsregeln oder Preishistorie im UI.
- Es tauchen inkonsistente Daten auf (Codes ohne Pauschaltyp, mehrere aktuelle Versionen).
- Das Frontend scheitert wiederholt an der Unterscheidung zwischen Version und Typ.

### Kleine Sofortmaßnahmen (unabhängig vom großen Umbau)
- [ ] Prüfen, ob Schwachstelle 4 und 5 tatsächlich auftreten. Falls ja: `update` und `deactivate` nur für die aktuelle Version erlauben oder immer auf die aktuelle Version des Codes umleiten.
- [ ] Partieller Unique-Index: `UNIQUE (tenant_id, flat_rate_code) WHERE is_current = true`. Vorher auf bestehende Duplikate prüfen.

---

## 2. E-Mail: Groß-/Kleinschreibung und Eindeutigkeit

### Problem in einem Satz
E-Mail-Adressen werden nirgends normalisiert. Alle Abfragen vergleichen exakt, und die Datenbank sichert die Eindeutigkeit nicht ab. Login und Dubletten-Prüfung hängen deshalb davon ab, wie der Nutzer seine Adresse eintippt.

### Ist-Zustand
| Stelle | Verhalten |
|---|---|
| `UserRepository.findByEmail` / `existsByEmail` | Native Query `WHERE email = :email AND status = 'ACTIVE'`, also exakter Vergleich (Postgres unterscheidet Groß-/Kleinschreibung) |
| `AuthService.registerNewTenant` → `UserService.createTenantOwner` | Speichert die E-Mail so, wie sie eingegeben wurde. Kein `trim`, kein `toLowerCase` |
| `UserService.createUser` / `persistUserWithTemporaryPassword` | Wie oben |
| `UserService.updateUser` | Eigener Vergleich mit `equalsIgnoreCase`, die Dubletten-Prüfung danach (`existsByEmail`) ist aber exakt |
| `DriverController` / `DriverService.createDriverUser` | Einzige Stelle mit `trim()`, aber ebenfalls ohne `toLowerCase` |
| `AuthService.login` | `findByEmail(loginRequest.getEmail())`, exakt |
| `AuthService.login` → JWT | Als `subject` wird die **eingegebene** E-Mail ins Token geschrieben, nicht `user.getEmail()` |
| `JWTService.validateRefreshToken` | Vergleicht `email.equals(user.getEmail())`, exakt |
| DB `users.email` | `VARCHAR(255) NOT NULL`, **kein** Unique-Index oder Unique-Constraint |

### Konkrete Schwachstellen
1. **Login scheitert bei anderer Schreibweise.** Wer sich als `Max@Firma.de` registriert, kann sich mit `max@firma.de` nicht anmelden und bekommt nur „ungültige Zugangsdaten“ zurück. Das betrifft vor allem Mobilgeräte, die den ersten Buchstaben automatisch groß schreiben.
2. **Dubletten mit anderer Schreibweise sind möglich.** `max@firma.de` und `Max@firma.de` können gleichzeitig als aktive Benutzer existieren, auch in verschiedenen Mandanten. Da der Login keinen Mandanten kennt, ist die E-Mail faktisch global die Identität.
3. **Keine Absicherung in der Datenbank.** Die Eindeutigkeit wird nur im Code per `existsByEmail` geprüft (Check-then-Insert). Zwei gleichzeitige Registrierungen mit derselben Adresse können beide durchkommen. Danach wirft `findByEmail` eine `IncorrectResultSizeDataAccessException`, und keiner der beiden kann sich mehr anmelden.
4. **Uneinheitliche Logik.** `updateUser` behandelt die E-Mail case-insensitive, alle anderen Stellen case-sensitive. Nur der Fahrer-Pfad trimmt.
5. **Falle für den Fix selbst.** Das JWT-`subject` ist die eingegebene Schreibweise. Macht man nur den Login case-insensitive, schlägt `validateRefreshToken` (`equals`) fehl, sobald Eingabe und gespeicherte Adresse sich in der Schreibweise unterscheiden. Ein Refresh ist dann nicht mehr möglich.

### Zielbild
- **Eine zentrale Normalisierung**, z. B. `EmailNormalizer.normalize(String)` → `trim().toLowerCase(Locale.ROOT)`. Sie wird an jeder Eingangsstelle angewendet: Registrierung, Login, User anlegen und ändern, Fahrer-User anlegen, Refresh-Token. Alternativ im DTO bzw. per `@PrePersist`/`@PreUpdate` an `User`, aber der Login braucht sie trotzdem explizit.
- **Gespeichert wird nur die normalisierte Form.** Dann reichen exakte Vergleiche in allen Queries.
- **JWT-`subject` immer aus `user.getEmail()`** (der gespeicherten, normalisierten Adresse) erzeugen, nie aus der Eingabe.
- **DB-Absicherung:** partieller Unique-Index
  `CREATE UNIQUE INDEX uk_users_email_active ON users (lower(email)) WHERE status = 'ACTIVE';`
  Der Index auf `lower(email)` schützt auch dann, wenn irgendwo die Normalisierung vergessen wird. `WHERE status = 'ACTIVE'` erhält das aktuelle Verhalten, dass gelöschte Benutzer ihre Adresse wieder freigeben.
- `DataIntegrityViolationException` des Index auf `domain.user.email.duplicate` (409) abbilden, damit die Race Condition sauber endet statt mit 500.
- Optional: `drivers.email` (Kontaktadresse) ebenfalls normalisieren. `DriverRepository.findByEmail` hat dasselbe Problem.

### Migration (Skizze)
1. Bestehende Daten prüfen:
   `SELECT lower(trim(email)), count(*) FROM users WHERE status = 'ACTIVE' GROUP BY 1 HAVING count(*) > 1;`
   Treffer manuell auflösen, bevor der Index angelegt wird.
2. Liquibase-Changeset: `UPDATE users SET email = lower(trim(email));` danach den partiellen Unique-Index anlegen.
3. Code: Normalizer einführen und an allen genannten Stellen verwenden, JWT-`subject` auf `user.getEmail()` umstellen, `equalsIgnoreCase` in `updateUser` durch normalisierten Vergleich ersetzen.
4. Bereits ausgestellte Refresh-Tokens mit großgeschriebenem `subject` werden nach der Migration ungültig (`equals` schlägt fehl). Entweder in Kauf nehmen (Nutzer melden sich neu an) oder `validateRefreshToken` übergangsweise case-insensitive vergleichen.

### Absicherung
- Tests: Registrierung mit `Max@Firma.de`, Login mit `max@firma.de` und mit `" MAX@FIRMA.DE "` funktioniert.
- Tests: Registrierung bzw. User-Anlage mit `max@firma.de`, wenn `Max@firma.de` schon existiert → 409.
- Test: Refresh-Token nach Login mit abweichender Schreibweise funktioniert.
- Integrationstest gegen echte Postgres-DB für den Unique-Index (zwei Inserts mit unterschiedlicher Schreibweise → Fehler).

### Warum Priorität hoch
- Betrifft direkt den Login, also die Nutzbarkeit für Fahrer auf dem Handy.
- Der Umbau ist klein und lokal (Auth- und User-Modul, eine Migration) und berührt keine Abrechnungslogik.

---

## 3. Migration auf Spring Boot 4.x

### Problem in einem Satz
Das Projekt läuft auf Spring Boot 3.5, der letzten 3.x-Linie. Neuere Bibliotheksversionen (jOOQ 3.20+, Testcontainers 2.x, Liquibase 5.x) gibt es nur mit Boot 4 ohne manuelle Versions-Overrides.

### Ist-Zustand
- Spring Boot **3.5.16**. Boot gibt vor: jOOQ 3.19.35, Liquibase 4.31.1, Testcontainers 1.21.4.
- Das jOOQ-Codegen-Plugin (`testcontainers-jooq-codegen-maven-plugin` 0.0.5) bringt eigentlich jOOQ 3.21, Liquibase 5.0.4 und Testcontainers 2.0.5 mit. Im Profil `jooq-codegen` wird es über Plugin-Dependencies auf die Boot-Versionen zurückgesetzt.
- Wie lange 3.5 noch Open-Source-Support bekommt: auf https://spring.io/projects/spring-boot#support prüfen.

### Zielbild
- Spring Boot **4.2.x**. Boot gibt dann jOOQ 3.21.x, Liquibase 5.0.x und Testcontainers 2.0.x vor, also genau die Versionen, die das Codegen-Plugin mitbringt.
- Die Plugin-Dependencies `jooq-codegen` und `liquibase-core` im Profil `jooq-codegen` können entfallen. Nur der Postgres-Treiber bleibt, weil das Plugin ihn als `provided` deklariert.
- jOOQ-Code mit 3.21 neu generieren und einchecken.

### Was betroffen ist
- Spring Framework 7, Spring Security 7 (Konfiguration der Auth- und Resource-Server), Jackson 3 (Paket `tools.jackson`), Hibernate 7, Jakarta EE 11.
- Testcontainers 2.x: Die Artefakte heißen anders (`org.testcontainers:testcontainers-postgresql` statt `postgresql`, `testcontainers-junit-jupiter`), die Pakete ändern sich (`org.testcontainers.postgresql.PostgreSQLContainer`).
- Abhängigkeiten mit eigener Version prüfen: springdoc (3.x für Boot 4), MapStruct, jjwt, Jacoco.
- Liquibase 5: Changelog und Checksummen gegen eine Kopie der Produktiv-DB prüfen.

### Ab wann es sich lohnt
Spätestens, wenn 3.5 keinen Open-Source-Support mehr bekommt oder ein Feature aus jOOQ 3.20+ gebraucht wird. Als eigener Branch, mit vollständiger Testsuite und Deployment auf Stage vorher.
