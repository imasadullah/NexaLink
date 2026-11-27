# 05 — Single-Laptop Deployment Architecture

| Field | Value |
|---|---|
| Document ID | DOC-05 |
| Version | 0.1 (Draft) |
| Date | 2026-11-17 |
| Related | DOC-04 Architecture, DOC-08 Backup, later docs 49–52 |
| Defaults | Windows 10/11 64-bit as primary OS [DEFAULT, Q-01]. Paths are illustrative and finalized in the Installation Guide |

---

## 1. Deployment Principle

The whole product runs on the client's laptop. No server, no cloud database. The laptop acts as a small server for itself only: services start at boot, listen on localhost, and are used through a browser on the same machine.

## 2. Deployment View

```mermaid
flowchart TB
  subgraph Laptop[Client laptop]
    Browser[Chrome or Edge] -->|http localhost:8080| App[ISP application service<br/>Spring Boot + Angular files]
    App --> MySQL[(MySQL service<br/>127.0.0.1 only)]
    App --> Data[Data folder<br/>attachments, logs, config, local backups]
  end
  App -. optional, internet .-> WA[WhatsApp Cloud API]
  App -. optional, internet .-> Lic[Vendor license service]
  Data -- backup copy --> USB[(External USB drive)]
```

## 3. Hardware Requirements

| Item | Minimum | Recommended |
|---|---|---|
| CPU | 64-bit dual-core, 2.0 GHz | Quad-core (Intel i5 / Ryzen 5 class) |
| RAM | 8 GB | 16 GB |
| Storage | 256 GB SSD, 30 GB free | 512 GB SSD, 100 GB free |
| External backup drive | 500 GB USB drive | 1 TB USB SSD/HDD (second drive for rotation advised) |
| Power | Healthy battery | UPS or reliable battery plus stable mains |
| Display | 1366×768 | 1920×1080 |
| Network | Not needed for core work | Stable internet for WhatsApp and license checks |

Rationale: MySQL and the Java runtime need memory. A 4 GB machine or a hard disk drive makes slow, fragile systems. Do not allow installation on laptops below the minimum.

## 4. Software Requirements

| Item | Requirement |
|---|---|
| OS | Windows 10/11 64-bit (primary). Linux (Ubuntu LTS) possible later. macOS not supported in v1 |
| Java | Vendor-supplied runtime bundled with the application. Client installs nothing |
| MySQL | MySQL Community Server (8.4 LTS or then-current LTS). Installed by the installer. **Legal review needed before redistributing it inside an installer** (Q-11). Default: installer downloads the official package |
| Browser | Current Chrome or Edge. Optional "install as app" for a window without browser chrome |
| Antivirus | Windows Security is sufficient. Exclude nothing by default (excluding data folders is not recommended) |
| Disk encryption | BitLocker (or equivalent) strongly recommended |

## 5. Runtime Topology

| Component | How it runs | Notes |
|---|---|---|
| MySQL | Windows service, automatic start, bound to 127.0.0.1 | Dedicated data directory. Strict, durable settings |
| Application | Windows service (via a service wrapper), automatic (delayed) start, depends on MySQL | Serves API and Angular files |
| Port | One application port, default 8080, configurable. Installer checks conflicts | MySQL port 3306 internal only |
| Browser URL | `http://localhost:8080` (desktop shortcut created by installer) | HTTP on loopback is acceptable. Optional local TLS is not required in v1 |
| Firewall | No inbound rules created | Both services reject non-loopback connections |
| Service account | Dedicated low-privilege account runs both services | Ordinary Windows users cannot read the data folder |

Recovery settings: the service manager restarts the application after a crash (for example after 1 minute, up to repeated attempts), and logs each restart.

## 6. Folder Structure (illustrative)

| Purpose | Location | Access |
|---|---|---|
| Program files (application, runtime, frontend build, tools) | `C:\Program Files\ISPManager\` | Read-only for service account |
| Configuration | `C:\ProgramData\ISPManager\config\` | Service account + Administrators |
| MySQL data | `C:\ProgramData\ISPManager\mysql\data\` | Service account only |
| Attachments | `C:\ProgramData\ISPManager\attachments\` (structure per CR-001 §9) | Service account only |
| Local backups | `C:\ProgramData\ISPManager\backups\` (default). **Strongly recommend moving to another disk/partition** | Service account only |
| Logs | `C:\ProgramData\ISPManager\logs\` | Service account + Administrators |
| Temporary uploads / quarantine | `C:\ProgramData\ISPManager\temp\` | Service account only |
| License cache and keys (public key only) | Stored in database and config | |
| External backup destination | Configured drive path (for example `E:\ISPManagerBackups\`) | Service account must be able to write |

Paths stored in the database are **relative** to the data root so the data root can move.

## 7. Configuration and Secrets

| Item | Handling |
|---|---|
| Application settings | Environment file in config folder plus business settings in DB |
| Database password | Generated randomly at install. Stored in config with restrictive permissions (and OS-protected where available). Never shown to the client |
| Application encryption key (for stored WhatsApp token) | Generated at install, stored protected, not included in backups. Integration credentials are re-entered after restore on a new laptop |
| Backup public key | Stored on laptop. Private key is **not** stored here (DOC-08) |
| License public key | Embedded in the backend |
| Logs | No passwords, tokens, CNIC numbers or full file paths of sensitive documents |

## 8. Installation Process (high level, detailed guide is doc 49)

1. Vendor runs a signed installer (or guided script) with administrator rights.
2. Pre-checks: OS, RAM, free disk, port availability, existing MySQL.
3. Create service account and folders with correct permissions.
4. Install MySQL. Apply hardened configuration. Create the application schema and least-privilege database account.
5. Install application and runtime. Register services. Start MySQL then the application (migrations run).
6. Run `bootstrap-admin` (guided): business record, first ISP Owner, one-time password shown once.
7. First login: change password. Owner sets up **backup passphrase and Recovery Kit** (print/store, DOC-08 §6).
8. Activate license (internet required).
9. Configure external backup drive. Run first backup and verify.
10. Set power plan (no sleep on AC, lid-close does nothing, or documented alternative). Create desktop shortcut.
11. Training and handover. Record installation details (Deployment ID, version) in the vendor's record.

Alternative first-run path for a replacement laptop: steps 1–5, then "Restore existing business from backup" instead of step 6 (DOC-08 §9).

## 9. Startup, Shutdown and Health

### 9.1 Startup sequence
MySQL service → application service → database connection check → schema migrations (pre-upgrade backup if a new version) → license state check → scheduler starts and performs catch-up → API ready → health "UP".

### 9.2 Shutdown
Windows shutdown or service stop triggers graceful shutdown: stop accepting requests, finish or safely pause running jobs, stop outbox worker, close database connections. MySQL stops last.

### 9.3 Health monitoring
| Check | Warning | Critical |
|---|---|---|
| Free disk on data drive | < 15% or < 10 GB | < 5% or < 2 GB (block uploads and large exports; warn Owner) |
| Last successful backup | > 25 h old | > 72 h old |
| Last external-drive backup | > 7 days old | > 30 days old |
| Scheduler heartbeat | > 10 min stale | > 60 min stale |
| Outbox backlog | Growing > 24 h | Failures above threshold |
| Database connection | Slow | Down |
| License | Grace period running | Expired (read-only) |

Results show on the Owner dashboard and the System Health page. Windows event log or a log file records service status.

## 10. Power and Sleep Policy

| Setting | Recommended |
|---|---|
| Sleep on mains power | Never |
| Lid close action | Do nothing (or accept that nothing runs while closed) |
| Hibernate | Disabled on mains for business hours |
| Windows Update restarts | Active hours set to business hours |
| Battery | Replace when degraded. UPS preferred |

If the laptop sleeps or is off: billing, reminders and backups do not run at that moment. On wake or start, catch-up runs. Reminders are sent late, never duplicated.

## 11. Failure Scenarios

| Scenario | What happens | Recovery |
|---|---|---|
| Laptop shut down normally | Graceful stop. Scheduled jobs wait | Start laptop. Services auto-start. Catch-up runs |
| Battery dies / power cut | Abrupt stop. MySQL crash recovery restores consistent state. In-flight transaction lost, committed data safe | Start laptop. Check Health page. Review last operation |
| MySQL service stops | Application shows "database unavailable". No writes accepted. Jobs pause | Service auto-restart. If not, restart service. See Troubleshooting (doc 54) |
| Application crashes | Service manager restarts it. Jobs resume from persisted state | Check logs if repeated |
| Disk full | Uploads/backups refused. Health critical | Free space or move backups/attachments. Contact vendor |
| Hard disk fails | Local data may be lost | Restore from external backup onto a replacement laptop (DOC-08 §9) |
| Database corruption | Application refuses to start or shows errors | Restore latest verified backup. Vendor assists |
| Forgot Owner password | Recovery with recovery code or vendor-signed reset token (DOC-06 §9) | Vendor verifies identity out-of-band |
| Forgot backup passphrase / lost recovery kit | Existing backups cannot be decrypted | Prevention: store kit safely, optional vendor escrow. Without it, backups are unrecoverable (documented) |
| Laptop stolen | Data protected only by Windows login and disk encryption | BitLocker recommended. Restore on new laptop. Vendor can revoke old deployment |
| Laptop replaced | Install, activate license transfer, restore | DOC-08 §9 |
| Internet down | Core work continues. WhatsApp queued. License uses grace period | Automatic when internet returns |
| System clock wrong | License and schedule anomalies | Fix time. Health page warns on large clock jumps |

## 12. Upgrade and Rollback (summary, doc 51 has detail)

1. Owner/vendor starts update (signed installer package).
2. Application enters maintenance mode. Automatic pre-upgrade backup created and verified.
3. New version installed. Schema migrations run.
4. Health check. If failed, **rollback**: stop services, reinstall previous version, restore the pre-upgrade backup (migrations are forward-only, so data rollback is by backup).
5. Update recorded in system history.

Updates are manual or "notify only" in v1. Automatic silent updates are not used.

## 13. Operational Roles

| Role | Duties |
|---|---|
| ISP Owner | Daily use, user management, backups, external drive rotation, protect recovery kit |
| Vendor support | Installation, activation, upgrades, recovery assistance, license management |
| Staff | Normal use, log out when done |

## 14. Security Notes for the Shared Laptop

- Each person has an application login. Windows login is separate and should also be password-protected.
- Do not leave the browser logged in. Idle timeout protects against forgetfulness.
- Do not use the application data folders as general file storage.
- Anyone with Windows administrator access can read local data. Use BitLocker and trusted administrators.
- Keep the external backup drive in a different location when possible (fire, theft).

## 15. Out-of-Scope Deployment (not supported now)

LAN access from other computers; remote staff access; internet-exposed instance; cloud hosting; multiple businesses in one installation. If a future change request enables LAN access, it must add TLS, firewall rules, network authentication hardening, rate limiting and a review of every "localhost" assumption.

## 16. Open Items

| ID | Item |
|---|---|
| DP-01 | Final service wrapper tool |
| DP-02 | Installer technology and code-signing certificate |
| DP-03 | MySQL packaging decision (Q-11) |
| DP-04 | Whether to offer optional local TLS |
| DP-05 | Linux support timing |
