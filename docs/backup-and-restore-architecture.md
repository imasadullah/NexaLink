# 08 — Backup and Restore Architecture

| Field | Value |
|---|---|
| Document ID | DOC-08 |
| Version | 0.1 (Draft) |
| Date | 2026-11-17 |
| Related | DOC-03 SRS §3.21, DOC-04 §6.4, DOC-05, DOC-07, CR-001 |
| Status | Backup and restore are mandatory and a **go-live gate** (no production data before tested restore). |

---

## 1. Goals and Targets

| Goal | Target (proposed) |
|---|---|
| Never lose committed business data beyond the backup interval | RPO ≤ 24 h by default. Configurable down to 1 h for database-only backups |
| Recover on a replacement laptop | RTO ≤ 1 h after hardware is ready |
| Detect bad backups early | Every backup verified. Periodic restore drills |
| Protect confidentiality | Encrypted. Laptop theft does not expose backup contents |
| Survive disk failure | At least one copy on a separate physical device |
| Never block legitimate recovery | Restore is never blocked by license state |
| Operable by non-technical owner | Guided screens, plain warnings |

## 2. Scope of a Backup

| Included | Excluded |
|---|---|
| Complete application database (customers, connections, employees, packages, charges, installations, invoices, payments, allocations, receipts, ledger, balances, complaints, incidents, inventory, messages, users, roles, settings, audit, backup/restore history) | Thumbnails (regenerable) |
| Attachment files (payment proofs, documents, photos) and attachment metadata | Logs, temporary and quarantine files |
| Backup manifest and checksums | Secrets: database password, application encryption key, WhatsApp token (re-entered after restore on a new laptop) |
| Non-secret configuration snapshot (settings already in database) | MySQL system schemas and accounts |
| | License private material (none exists locally). Entitlement is re-validated after restore |

## 3. Components

| Component | Role |
|---|---|
| Backup Scheduler | Triggers daily/weekly/monthly/pre-upgrade backups from the backend, with catch-up |
| Backup Engine | Runs the 8-step procedure in §5 |
| Crypto Service | Encrypts/decrypts with hybrid scheme (§6) |
| Destination Manager | Manages local folder and external drive copies, detects drive presence |
| Verifier | Integrity checks at three levels (§8) |
| Retention Manager | Applies retention without ever deleting the last safe backups |
| Restore Orchestrator | Runs the restore state machine (§9) with maintenance mode |
| Backup UI | Settings → Backup & Restore (history, manual backup, verify, restore, export, recovery kit) |

## 4. Backup Types

| Type | Trigger | Retention default |
|---|---|---|
| Daily | Scheduled (default 21:00 local, configurable) | 30 days |
| Weekly | First daily backup of the week (default Sunday) promoted | 4 weeks |
| Monthly | First daily backup of the month promoted | 12 months |
| Manual | Owner/authorized user | Kept until deleted by authorized user |
| Pre-upgrade | Automatic before a software or schema update | Keep the last 5 |
| Pre-restore (safety) | Automatic before a restore | Keep the last 5 |

Promotion means labeling an existing backup, not creating extra full copies when avoidable.

**Catch-up:** if the laptop was off at the scheduled time, the backup runs at next start (after a short delay so startup is not slowed) and then the normal schedule resumes. A dashboard banner shows when the last successful backup is older than expected.

## 5. Backup Procedure

1. **Pre-checks:** license state irrelevant (backup always allowed). Not in maintenance mode (except pre-restore). Free space at destination ≥ 2 × estimated size, else fail with clear message. Acquire a backup lock (one backup at a time).
2. **Database snapshot:** use a consistent logical dump of the application schema taken inside a single consistent transaction snapshot so it is internally consistent without stopping the application. Credentials come from a protected options file, never the command line or logs.
3. **Attachment manifest:** record the list and checksums of active attachments referenced in the database at dump time.
4. **Attachment copy:** copy exactly those files. Files added after the dump are ignored (harmless). Files voided or deleted after the dump are still present because purge is delayed beyond the backup interval (retention area), so the backup stays consistent with its database snapshot.
5. **Package:** place dump, attachments, manifest and checksums in one archive container.
6. **Encrypt:** hybrid encryption (§6). Output one encrypted file with a small unencrypted header.
7. **Place and verify:** write to the local backup folder. Level-1 verification (§8). Copy to the external destination if present, verify copy by checksum.
8. **Record:** write `backup_history` (type, times, size, counts, versions, checksum, destinations, verification, result). On failure, record the error, raise a notification, keep logs. Then run retention.

Backup runs at low priority to avoid slowing staff. The application stays usable.

### 5.1 Manifest contents
Format version; application version; database schema (migration) version; business ID; deployment ID; backup type and ID; creation time (UTC); counts (rows per major table, attachments); sizes; checksum of each component; attachment list with checksums; key identifier; encryption parameters (no secrets). Used for compatibility checks and verification.

### 5.2 File naming
`<business-code>_<type>_<UTC-timestamp>_<short-id>.ispbak` plus a sidecar checksum record in `backup_history`.

## 6. Encryption and Key Management

### 6.1 Problem
Scheduled backups must be encrypted **without a person present**, yet a stolen laptop must not expose or let thieves decrypt the backups stored beside it. Storing a passphrase on the laptop defeats the purpose.

### 6.2 Design (D-010): hybrid encryption with an offline private key
1. At setup, the system generates an **asymmetric backup key pair**.
2. The **public key** stays on the laptop. The **private key** is exported once into the **Recovery Kit**, protected by a passphrase chosen by the Owner, and **removed from the laptop**.
3. Each backup generates a fresh random symmetric data key. The data is encrypted with authenticated encryption (AES-256-GCM, streamed in chunks).
4. The data key is wrapped (encrypted) with the public key (RSA-OAEP with a strong key size) and stored in the backup header.
5. To read a backup, the Owner supplies the Recovery Kit and passphrase. The private key unwraps the data key.

Result: the laptop can create backups but cannot read them. Theft of laptop and backups together does not reveal data without the Recovery Kit and passphrase.

### 6.3 Recovery Kit
| Item | Handling |
|---|---|
| Contents | Passphrase-protected private key file, key ID, business ID, a printable recovery sheet |
| Creation | Owner sets passphrase at first login. System displays/prints the sheet and saves a kit file to a location the Owner chooses (USB, not the laptop only) |
| Storage advice | At least two copies in different places (for example safe at home plus the vendor-held sealed copy if escrow chosen). Passphrase written separately from the key file |
| Verification | System asks the Owner to prove the kit works (decrypt a small test block) before completing setup |
| Rotation | Owner can generate a new key pair. New backups use the new key. Old backups still need the old kit (kept on a key ID list) |
| Loss | Without the kit and passphrase, existing backups are **unrecoverable**. Documented and acknowledged by the Owner during setup |
| Optional vendor escrow | If the Owner opts in, a copy of the passphrase-protected kit is held by the vendor under a written agreement. Off by default |

### 6.4 Alternative considered
Passphrase-only encryption (simpler) requires either entering the passphrase for every scheduled backup (impractical) or storing it locally (weak). Rejected as default. It remains a fallback if the Recovery Kit approach proves too hard for a client.

### 6.5 Other crypto rules
Standard JDK crypto providers only. Random IV per chunk. Integrity tag verified before any data is used. Key IDs in header. No keys in logs. Constant-time comparisons for checksums.

## 7. Destinations and Retention

### 7.1 Destinations
| Destination | Use |
|---|---|
| Local backup folder | Primary landing area. **Should be on a different disk or partition than MySQL data when possible** |
| External USB drive | Required for real protection. Path configured by Owner. Copy and verify after each backup. If drive is absent, backups stay local, marked "external copy pending", retried when the drive appears, and a banner warns |
| Manual export/download | Owner can download an encrypted backup file (`backup.export`) for another location |
| Cloud storage | Not in the current release |

Rules: warn if every backup sits on the same physical disk as the database; warn if the last external copy is older than the warning threshold (default 7 days). Recommend two rotating external drives, one kept off-site.

### 7.2 Retention
Defaults: daily 30 days, weekly 4 weeks, monthly 12 months; configurable. Retention never deletes:
- the newest verified backup,
- the newest verified backup present on an external destination,
- backups marked "protected" by the Owner,
- pre-upgrade/pre-restore backups within their keep-last-5 rule.
Retention actions are logged. Deletion happens after a successful new backup, never before.

### 7.3 Storage planning
Rough size = database size + attachments size, compressed (images do not compress much). Early installations are small (database tens to hundreds of MB, attachments ~1 GB per year at 300 non-cash payments/month). With default retention (about 46 retained backups), plan external capacity as ~ 46 × backup size plus growth, or use the incremental evolution (§14). The UI shows projected space and warns before it runs out.

## 8. Verification

| Level | Needs key? | What | When |
|---|---|---|---|
| L1 Structural | No | Header valid, file size matches, outer checksum matches, copy matches source | After every backup and copy |
| L2 Full decrypt and check | Yes (Recovery Kit) | Decrypt fully, check every component checksum, manifest consistency, attachment checksums | On demand, and recommended monthly |
| L3 Restore drill | Yes | Restore into a scratch schema and scratch folder, run integrity and financial checks, discard | On demand ("Test restore"), reminded quarterly |

Verification status is shown per backup: Unverified, L1 verified, L2 verified, L3 drilled. Restore requires at least L1 and performs L2 as part of restore.

## 9. Restore Architecture

### 9.1 Preconditions
- User holds `backup.restore` and re-authenticates.
- Recovery Kit and passphrase are provided (for that backup's key ID).
- Backup compatible: application version/schema version of backup ≤ current (older backups are migrated forward after restore). Newer than the installed application is refused with instructions to update.
- **Business identity match:** the backup's business ID equals this installation's business ID. A mismatch is refused (prevents loading another business's data). Fresh installation restore (§9.4) adopts the business ID from the backup after vendor license check.
- Free space for staging copy + safety backup.

### 9.2 Restore workflow (state machine)
| # | State | Action |
|---|---|---|
| 1 | Select | Authorized user selects a backup. UI shows date/time, type, size, version, verification status, location, and **data replacement warning** (changes since that backup will be lost) |
| 2 | Confirm | Typed confirmation phrase plus re-authentication |
| 3 | Safety backup | Create "pre-restore" backup of current data (if the current system is readable). Abort if this fails unless the user explicitly accepts the risk |
| 4 | Maintenance mode | Block normal API use, stop scheduler and outbox worker, end all sessions. Show a maintenance page. Only restore progress is visible |
| 5 | Validate | Decrypt and verify (L2). Check manifest, versions, business ID, checksums |
| 6 | Stage | Restore database into a **new staging schema** and attachments into a **new staging folder**. The live data is untouched so far |
| 7 | Migrate and verify | If the backup is from an older schema, apply migrations on the staging schema. Run checks: row counts vs manifest, attachment presence and checksums, financial reconciliation (ledger vs balances, invoice totals vs allocations), referential integrity, at least one active Owner |
| 8 | Switch | Atomically point the application configuration to the staging schema and folder, restart the application service. The previous schema and folder are kept as **rollback copies** for a configurable period (default 14 days) |
| 9 | Post-restore protections | See §10 |
| 10 | Record and resume | Write `restore_history`, audit, exit maintenance mode. Prompt the Owner with the post-restore checklist |

Failure at any step before 8 leaves the live system unchanged and exits maintenance mode. Failure after 8 allows **rollback**: switch configuration back to the retained previous schema and folder. This is why staged restore is used instead of overwriting (D-011).

### 9.3 Same-laptop restore
Used for corruption or mistaken changes. Steps in §9.2 apply directly.

### 9.4 Replacement-laptop procedure (disaster recovery)
1. Prepare the new laptop (DOC-05 requirements).
2. Install the software (installer, services). **Do not run bootstrap-admin.**
3. First-run screen offers **"Restore existing business from backup"**.
4. Attach the external drive (or copy the backup file). Select the backup.
5. Provide the Recovery Kit and passphrase.
6. Vendor-approved **license deployment transfer**: the new installation activates against the existing business license. The vendor retires the old deployment. If the license cannot be activated yet (for example no internet), the restore still proceeds and the system opens in read-only mode until activation. **Data is never withheld.**
7. Run restore workflow §9.2 (no safety backup step, no existing data).
8. Re-enter integration secrets (WhatsApp token) and external drive path. Create new Recovery Kit keys if desired.
9. Run verification checklist and a fresh backup immediately.

If only the database or only the attachment folder was lost (partial loss), the Owner restores from the latest backup, then uses the attachment reconciliation report (§10) to see what is missing.

## 10. Post-Restore Protections

Restoring an older backup moves the data back in time. Real-world actions after that backup (receipts handed out, messages sent, invoices delivered) are not undone. The system therefore applies protections:

| Risk | Protection |
|---|---|
| **Duplicate receipt/invoice numbers** (paper receipts issued after the backup point carry numbers the restored database will reuse) | Show the highest known numbers in the restored data and ask the Owner for the highest receipt/invoice numbers actually issued since. Advance sequences above them. Optionally add a safety gap. Record the decision |
| **Duplicate or stale WhatsApp messages** (queue states roll back, so sent messages may appear pending) | All pending, sending and scheduled messages created before the restore are moved to **Held for review**. Nothing auto-sends. Owner releases or cancels them |
| **Billing catch-up re-issuing invoices already delivered** | Billing catch-up pauses until the Owner confirms. The preview shows which periods exist in the restored data. Customers may already have received later invoices |
| **Lost payments** (cash received after backup) | Show the backup timestamp prominently. Provide a "recovery reconciliation" report listing the data window that may need re-entry |
| **Sessions and tokens** | All sessions end. Users log in again. Recovery codes remain valid only if present in backup |
| **Attachments missing or mismatched** | Reconciliation report: database rows with missing files, files without rows, checksum mismatches. Missing files do not block restore |
| **License state** | Re-validated. Offline grace period honored |
| **Integration secrets** | Not restored. Must be re-entered |

## 11. Maintenance Mode

A system state that returns a clear "maintenance in progress" response to all normal API calls and screens, stops background jobs, rejects uploads, and allows only restore/upgrade administration. It is entered by restore and upgrade procedures and cleared by their completion or rollback. A crash during maintenance leaves the system in maintenance mode on next start with recovery instructions (never silently returns to normal with half-restored data).

## 12. Failure Handling

| Failure | Behavior |
|---|---|
| Backup fails (disk full, MySQL error, drive removed) | Recorded as failed, owner notified in-app (and optionally via WhatsApp), retried per policy. Previous good backups preserved |
| Corrupt backup file | Verification fails and flags it. Retention does not count it as a good backup. Next backup runs |
| External drive missing | Marked pending. Banner after threshold |
| Wrong passphrase or kit | Decryption refused. Attempts logged. Nothing modified |
| Restore validation fails | Abort before switching. Live data untouched |
| Power loss during backup | Partial file discarded on restart (temporary name until complete). Catch-up re-runs |
| Power loss during restore before switch | Live data untouched. Maintenance mode shows recovery steps |
| Power loss during switch | Switch is a single configuration change with the previous pointer preserved. Startup detects and resolves state |
| Restore finishes but checks flag issues | Owner sees warnings and may roll back within retention window |

## 13. Backup & Restore User Interface (Settings → Backup & Restore)

| Section | Content |
|---|---|
| Status | Last success, last external copy, next scheduled, warnings, free space |
| Backup now | Manual backup with progress |
| History | List with type, date, size, verification, locations, result |
| Verify | L1/L2 verify and Test restore |
| Schedule and retention | Times, tiers, retention, destinations, drive path |
| Recovery Kit | Setup, regenerate, confirm test, key ID list |
| Restore | Wizard of §9.2 |
| Export | Download encrypted file (`backup.export`) |
| Rollback | Appears after a restore for the retention window |

Only users with the relevant `backup.*` permissions see it. Restore and key operations require re-authentication.

## 14. Evolution and Options

| ID | Option | Status |
|---|---|---|
| BK-E1 | **Incremental attachment repository** (D-019): database archive per backup plus a shared, deduplicated, encrypted attachment store referenced by manifests. Cuts storage when attachments grow large. Adopt when full backups exceed a configurable size (for example 5 GB) or external drive space is tight | Planned evolution, not v1 |
| BK-E2 | Database-only quick backups (hourly) for tighter RPO, clearly labeled "not complete" | Optional v1.1 |
| BK-E3 | Point-in-time recovery using MySQL binary logs | Optional, adds complexity and disk use (A-04) |
| BK-E4 | Cloud destination | Out of scope now |
| BK-E5 | Scheduled L2 verification and quarterly restore drill reminders | Should have |
| BK-E6 | Vendor escrow of the recovery kit | Optional, off by default |

## 15. Requirements Traceability

| Requirement | Section |
|---|---|
| FR-BKP-001/002 scheduled and manual | §4, §5 |
| FR-BKP-003 contents | §2, §5 |
| FR-BKP-004 encryption | §6 |
| FR-BKP-005 external drive | §7 |
| FR-BKP-006 verification | §8 |
| FR-BKP-007 retention | §7.2 |
| FR-BKP-008 history/failure notification | §5, §12, §13 |
| FR-BKP-009 pre-upgrade | §4 |
| FR-BKP-010 restore workflow | §9.2 |
| FR-BKP-011 replacement laptop | §9.4 |
| FR-BKP-012 export | §7.1, §13 |
| FR-BKP-013 post-restore protections | §10 |
| FR-BKP-014 restore drill | §8 |
| FR-BKP-015 permissions | §13 |
| FR-LIC-004 restore never blocked | §1, §9.4 |

## 16. Test Seeds (for doc 56)

Successful daily and manual backup; failed backup (disk full, drive removed); corrupt file detection; wrong passphrase; missed schedule catch-up; retention keeps last verified backups; external copy pending then completes; restore on original laptop; restore on replacement laptop with license transfer; restore with older schema; restore failure before switch leaves live data intact; rollback after restore; attachment reconciliation; financial reconciliation after restore; held messages after restore; sequence advance prompt; power loss during backup and during restore; maintenance mode behavior; unauthorized user cannot see or call backup endpoints.

## 17. Open Items

| ID | Item |
|---|---|
| BK-01 | Confirm external USB drive is mandatory for the first client (Q-08) |
| BK-02 | Confirm backup time default (21:00) with the client's working hours |
| BK-03 | Decide vendor escrow policy |
| BK-04 | Decide retention defaults for pre-upgrade/pre-restore backups |
| BK-05 | Confirm full-archive v1 vs incremental repository (D-019) |
| BK-06 | Finalize archive container and compression choices (doc 25) |
