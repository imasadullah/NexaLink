# 10 — Data Dictionary and Entity Relationship Diagram

| Field | Value |
|---|---|
| Document ID | DOC-10 |
| Version | 0.4 (Draft) |
| Date | 2026-12-20 |
| Covers original deliverables | #19 Database Design, #20 ERD, #21 Data Dictionary, #22 Table Relationships, #23 Indexing, #24 Financial Integrity (detail), #25 Backup Data Structure |
| Refines | DOC-07 (plan). Where this document differs from DOC-07, this document wins (see DOC-19 errata) |
| Enum values and formats | DOC-09 |

---

## 1. Notation

| Symbol | Meaning |
|---|---|
| **STD** | Standard columns: `id` BIGINT PK auto-increment, `public_id` CHAR(36) unique (UUID, API identifier), `created_at` DATETIME(3), `created_by` BIGINT FK app_user (nullable for system), `updated_at` DATETIME(3), `updated_by` BIGINT null, `version` INT (optimistic lock). All mutable tables use STD unless stated |
| **APP** | Append-only table. Columns `id` BIGINT PK, `created_at`, `created_by`, no update/delete by the application, no `version`, no `public_id` unless listed |
| **N** | Nullable. Everything else NOT NULL |
| **U** | Unique. `U(a,b)` = composite unique |
| **FK→t** | Foreign key to table `t`(id). Restrict on delete unless stated |
| Types | `V(n)` VARCHAR(n), `T` TEXT, `D` DATE, `DT` DATETIME(3) UTC, `M` DECIMAL(14,2), `Q` DECIMAL(12,2) quantity, `B` BOOLEAN (default shown), `I` INT, `BI` BIGINT, `J` JSON, `E` string enum from DOC-09 (stored VARCHAR(30) with CHECK) |
| Charset | utf8mb4, InnoDB |

## 2. Entity Relationship Diagram (core)

```mermaid
erDiagram
  customer ||--o{ customer_connection : has
  customer ||--o{ customer_address : has
  customer ||--o{ invoice : billed
  customer ||--o{ payment : pays
  customer ||--o{ customer_ledger : accrues
  customer ||--|| customer_balance : caches
  customer_connection }o--|| internet_package : uses
  customer_connection }o--|| network_zone : in
  customer_connection ||--o{ customer_connection_history : logs
  internet_package ||--o{ package_history : prices
  invoice ||--o{ invoice_detail : contains
  payment ||--o{ payment_allocation : allocates
  invoice ||--o{ payment_allocation : receives
  payment ||--|| receipt : issues
  receipt ||--o{ receipt_print_log : printed
  payment }o--|| payment_method : via
  invoice ||--o{ credit_note : corrected_by
  installation }o--|| customer : for
  installation ||--o{ installation_charge : charges
  installation ||--o{ installation_assignment : assigned
  installation ||--o{ installation_equipment : uses
  complaint }o--|| customer : from
  complaint ||--o{ complaint_assignment : assigned
  network_incident ||--o{ incident_customer : affects
  incident_customer }o--|| customer_connection : targets
  notification_queue }o--|| notification_template : uses
  inventory_item ||--o{ equipment_unit : serials
  inventory_item ||--o{ inventory_transaction : moves
  equipment_unit ||--o{ customer_equipment : held_by
  app_user ||--o{ user_role : has
  role ||--o{ user_role : grants
  role ||--o{ role_permission : holds
  permission ||--o{ role_permission : in
  role ||--o{ role_permission_default : defaults
  permission ||--o{ role_permission_default : default_for
  app_user ||--o{ user_session : opens
  attachment ||--o{ attachment_link : linked
  attachment }o--|| attachment_category : typed
```

Relationship rules not visible in the diagram: `attachment_link` points to any record by (`entity_type`, `entity_id`); ledger rows reference their source by (`reference_type`, `reference_id`); `app_user` optionally links to one `employee`.

## 3. Business and Configuration

| Table | Columns |
|---|---|
| **business** (STD, singleton) | `singleton_key` TINYINT U default 1 (enforces one row), `name` V(200), `legal_name` V(200) N, `phone` V(20) N, `email` V(150) N, `timezone` V(50), `currency` CHAR(3), `license_business_id` V(64) N U, `deployment_id` CHAR(36) U, `initialized_at` DT, `logo_attachment_id` BI N FK→attachment |
| **business_address** (STD) | `business_id` FK→business, `address_type` V(20), `line1` V(300), `line2` V(300) N, `city` V(100), `district` V(100) N, `province` V(100) N, `country` V(100), `is_primary` B(false) |
| **business_setting** (STD) | `setting_key` V(100) U, `setting_value` V(1000), `value_type` V(20) (STRING, INT, BOOL, DECIMAL, TIME, JSON), `description` V(300) N |
| **system_setting** (STD) | same shape as business_setting (technical settings) |
| **application_configuration** | `config_key` V(100) U, `config_value` V(1000), `updated_at`, `updated_by`. Holds `maintenance_mode`, `active_schema`, `active_attachment_root` pointers, `last_clock_seen_utc` |
| **number_sequence** | `sequence_key` V(50) U, `prefix` V(10), `padding` TINYINT, `next_value` BI, `reset_policy` V(10) (NONE/YEARLY), `last_reset_year` I N, `version` I. Row-locked when allocating |
| **idempotency_key** (APP) | `idem_key` CHAR(36) U, `operation` V(60), `request_hash` CHAR(64), `result_type` V(40), `result_id` BI N, `user_id` BI, `expires_at` DT |

## 4. Identity and Security

| Table | Columns |
|---|---|
| **employee** (STD) | `code` V(20) U, `full_name` V(150), `phone` V(15) N, `cnic` CHAR(13) N, `address` V(300) N, `designation` V(100), `department` V(100) N, `joining_date` D, `salary` M N, `status` E (ACTIVE/INACTIVE/LEFT), `remarks` V(1000) N |
| **app_user** (STD) | `username` V(32), `username_normalized` V(32) U, `full_name` V(100), `phone` V(15) N, `email` V(150) N, `password_hash` V(100), `status` E, `must_change_password` B(true), `failed_attempts` I(0), `locked_until` DT N, `consecutive_lockouts` I(0) (escalation count; reset on successful login or Owner unlock), `last_login_at` DT N, `employee_id` BI N U FK→employee, `role_version` I(1) (incremented on any role/permission change affecting the user), `password_changed_at` DT |
| **role** (STD) | `name` V(80) U, `description` V(300) N, `is_system` B(false), `is_protected` B(false) (Owner), `active` B(true) |
| **permission** | `id`, `code` V(80) U, `area` V(40), `description` V(300). Seeded, not editable |
| **role_permission** | `role_id` FK, `permission_id` FK, `data_scope` V(20) default ALL (ALL/ASSIGNED/OWN_CREATED). U(role_id, permission_id) |
| **role_permission_default** (APP, V005) | `role_id` FK, `permission_id` FK, `data_scope` V(20) (ALL/ASSIGNED/OWN_CREATED). Immutable, versioned baseline mappings for the six system roles; U(role_id, permission_id) |
| **user_role** | `user_id` FK, `role_id` FK, `assigned_at` DT, `assigned_by` BI. U(user_id, role_id) |
| **user_session** | `id`, `public_id` CHAR(36) U, `token_hash` CHAR(64) U, `user_id` FK, `created_at` DT, `last_activity_at` DT, `idle_expires_at` DT, `absolute_expires_at` DT, `ended_at` DT N, `end_reason` V(30) N, `user_agent` V(300) N. Public UUID is the API session identifier (V006) |
| **credential_reset** | `user_id` FK, `reset_type` V(20) (RECOVERY_CODE, VENDOR_TOKEN, OWNER_RESET), `token_hash` CHAR(64), `issued_at` DT, `expires_at` DT N, `used_at` DT N, `issued_by` BI N |
| **password_history** (APP) | `user_id` FK, `password_hash` V(100), `changed_at` DT |
| **login_history** (APP) | `username_attempted` V(32), `user_id` BI N, `result` V(20) (SUCCESS, FAILED, LOCKED, LOGOUT, TIMEOUT, SUPERSEDED, FORCED_END), `reason` V(100) N, `session_id` BI N, `occurred_at` DT |
| **audit_log** (APP) | `occurred_at` DT, `user_id` BI N, `username` V(32) N, `action` V(80), `entity_type` V(60) N, `entity_id` V(64) N, `summary` V(1000), `details` J N, `result` V(20), `correlation_id` CHAR(36) |
| **approval_request** (STD) | `request_type` V(40) (PAYMENT_REVERSAL, REFUND, INVOICE_CANCEL), `target_type` V(40), `target_id` BI, `payload` J, `reason` V(500), `requested_by` BI FK, `requested_at` DT, `status` E, `decided_by` BI N, `decided_at` DT N, `decision_reason` V(500) N |

## 5. Customers and Connections

| Table | Columns |
|---|---|
| **customer** (STD) | `code` V(20) U, `full_name` V(150), `guardian_name` V(150) N, `cnic` CHAR(13) N, `phone` V(15), `alt_phone` V(20) N, `whatsapp_number` V(16) N, `email` V(150) N, `customer_type` E, `registration_date` D, `status` E, `remarks` V(1000) N |
| **customer_address** (STD) | `customer_id` FK, `address_type` V(20) (HOME, BILLING, OTHER), `country` V(100), `city` V(100), `area` V(100) N, `street` V(300), `is_primary` B(false) |
| **customer_connection** (STD) | `code` V(20) U, `customer_id` FK, `address_line` V(300), `city` V(100), `area` V(100) N, `package_id` FK→internet_package, `monthly_price` M (effective price snapshot, changes only through package change or override), `price_overridden` B(false), `zone_id` FK→network_zone, `status` E, `activation_date` D N, `last_activated_on` D N (latest transition to ACTIVE), `terminated_on` D N, `remarks` V(1000) N |
| **customer_connection_history** (APP) | `connection_id` FK, `change_type` V(20) (STATUS, PACKAGE, PRICE, ZONE, ADDRESS), `old_value` V(300) N, `new_value` V(300) N, `effective_date` D, `reason` V(500) N |

## 6. Catalogue (Packages, Services, Charges, Tax)

| Table | Columns |
|---|---|
| **internet_package** (STD) | `name` V(100) U, `speed_mbps` I, `description` V(500) N, `billing_cycle` V(20) default MONTHLY, `taxable` B(false), `tax_rate_id` BI N FK→tax_rate, `active` B(true) |
| **package_history** (STD) | `package_id` FK, `price` M, `valid_from` D, `valid_to` D N, `reason` V(300) N. No overlapping ranges per package (service-enforced) |
| **additional_service** (STD) | `name` V(100) U, `description` V(300) N, `price` M, `recurring` B(true), `taxable` B(false), `active` B(true) |
| **connection_service** (STD) | `connection_id` FK, `service_id` FK, `price` M, `start_date` D, `end_date` D N |
| **charge_type** (STD) | `code` V(40) U, `name` V(100) U, `pricing_method` E, `unit_label` V(20) N, `taxable` B(false), `active` B(true) |
| **charge_rate** (STD) | `charge_type_id` FK, `rate` M, `valid_from` D, `valid_to` D N |
| **tax_rate** (STD) | `name` V(60) U, `percentage` DECIMAL(5,2), `valid_from` D, `valid_to` D N, `active` B(true) |
| **network_zone** (STD) | `name` V(100) U (case-insensitive), `description` V(300) N, `active` B(true) |

## 7. Installation

| Table | Columns |
|---|---|
| **installation** (STD) | `code` V(20) U, `customer_id` FK, `connection_id` BI N FK, `zone_id` BI N FK, `address_line` V(300), `status` E, `requested_at` DT, `requested_by` BI FK, `approved_at` DT N, `approved_by` BI N, `scheduled_date` D N, `completed_at` DT N, `cable_length_m` Q N, `config_verified` B(false), `config_verified_by` BI N, `remarks` V(1000) N |
| **installation_charge** (STD) | `installation_id` FK, `charge_type_id` FK, `description` V(200), `unit_price` M, `quantity` Q, `tax_percent` DECIMAL(5,2), `tax_amount` M, `line_total` M, `customer_charge_id` BI N FK |
| **installation_assignment** (STD) | `installation_id` FK, `employee_id` FK, `role_type` V(20) (INSTALLER, CONFIGURATOR), `assigned_at` DT, `assigned_by` BI, `ended_at` DT N, `end_reason` V(300) N |
| **installation_equipment** (STD) | `installation_id` FK, `item_id` FK, `equipment_unit_id` BI N FK, `quantity` Q, `notes` V(300) N |
| **installation_history** (APP) | `installation_id` FK, `from_status` E N, `to_status` E, `remarks` V(500) N |

## 8. Billing, Payments, Ledger

| Table | Columns |
|---|---|
| **billing_run** (STD) | `run_type` V(20) (SCHEDULED, CATCH_UP, MANUAL, SWEEP), `period_start` D, `period_end` D, `status` E, `started_at` DT, `finished_at` DT N, `invoices_created` I, `skipped` I, `errors` I, `error_detail` T N, `triggered_by` BI N. **No unique key on period** (invoice uniqueness is the guard) |
| **invoice** (STD) | `invoice_number` V(30) U, `customer_id` FK, `connection_id` BI N FK, `invoice_type` V(20) (RECURRING, ONE_TIME), `period_start` D N, `period_end` D N, `issue_date` D, `due_date` D, `subtotal` M, `tax_total` M, `total` M, `paid_amount` M(0) cached, `credited_amount` M(0) cached, `status` E, `billing_run_id` BI N FK, `cancelled_at` DT N, `cancelled_by` BI N, `cancel_reason` V(500) N, `notes` V(500) N, `recurring_key` V(60) N **U** (see rule below) |
| **invoice_detail** (immutable) | `invoice_id` FK, `line_no` I, `line_type` E, `description` V(300), `source_type` V(30) N, `source_id` BI N, `unit_price` M, `quantity` Q, `tax_percent` DECIMAL(5,2), `tax_amount` M, `line_total` M. U(invoice_id, line_no) |
| **customer_charge** (STD) | `customer_id` FK, `connection_id` BI N FK, `charge_type_id` BI N FK, `description` V(200), `unit_price` M, `quantity` Q, `tax_percent` DECIMAL(5,2), `tax_amount` M, `total` M, `status` V(20) (PENDING, INVOICED, CANCELLED), `invoice_id` BI N FK, `source_type` V(20) (MANUAL, INSTALLATION), `source_id` BI N |
| **payment_method** (STD) | `code` V(30) U, `name` V(60) U, `requires_reference` B, `requires_proof` B, `active` B(true), `sort_order` I |
| **payment** (STD) | `customer_id` FK, `method_id` FK, `amount` M, `received_at` DT, `transaction_reference` V(64) N, `transaction_reference_norm` V(64) N, `sender_name` V(100) N, `sender_account_masked` V(20) N, `status` E, `idempotency_key` CHAR(36) U, `proof_required` B, `proof_override` B(false), `override_reason` V(500) N, `override_by` BI N, `received_by` BI FK, `remarks` V(500) N, `reversed_at` DT N, `reversed_by` BI N, `reversal_reason` V(500) N, `verification_status` V(20) N (reserved) |
| **payment_allocation** | `payment_id` FK, `invoice_id` FK, `amount` M, `status` V(10) (ACTIVE, REVERSED), `allocated_at` DT, `allocated_by` BI N (null for system auto-apply), `reversed_at` DT N |
| **receipt** (STD) | `receipt_number` V(30) U, `payment_id` BI U FK, `issued_at` DT, `issued_by` BI, `status` E (ISSUED, VOID), `void_reason` V(500) N, `language` V(5), `balance_after` M, `snapshot_json` J (customer name, allocations, method, amounts at issue so reprints are identical) |
| **receipt_print_log** (APP) | `receipt_id` FK, `copy_type` V(10) (ORIGINAL, DUPLICATE), `format` V(20), `printed_at` DT, `printed_by` BI |
| **customer_ledger** (APP) | `customer_id` FK, `connection_id` BI N, `entry_type` E, `reference_type` V(30), `reference_id` BI, `entry_group` CHAR(36), `debit` M(0), `credit` M(0), `description` V(300), `posted_at` DT. CHECK: exactly one of debit/credit > 0 |
| **customer_balance** | `customer_id` BI U FK, `net_balance` M (sum debit − sum credit), `last_ledger_id` BI, `updated_at` DT, `version` I |
| **refund** (STD) | `refund_number` V(30) U, `customer_id` FK, `payment_id` BI N FK, `method_id` FK, `amount` M, `transaction_reference` V(64) N, `reason` V(500), `status` E, `refunded_at` DT N |
| **credit_note** (STD) | `credit_note_number` V(30) U, `invoice_id` FK, `customer_id` FK, `amount` M, `reason` V(500), `status` V(10) default ISSUED, `issued_at` DT |

**Recurring invoice uniqueness (MySQL has no partial unique index):** `recurring_key` is a nullable unique column filled with `<connection_id>:<period_start>` for non-cancelled RECURRING invoices and set to NULL when cancelled. Multiple NULLs are allowed, so a cancelled period can be re-billed, while two live invoices for the same period are impossible.

**Ledger sign convention:** invoice issue = debit; payment = credit; credit note = credit; refund = debit; payment reversal = debit; invoice cancellation = credit; late fee = debit. Net balance positive means the customer owes money.

## 9. Complaints

| Table | Columns |
|---|---|
| **complaint_category** (STD) | `name` V(100) U, `active` B(true), `sort_order` I |
| **complaint** (STD) | `code` V(20) U, `customer_id` FK, `connection_id` BI N FK, `category_id` FK, `priority` E, `status` E, `subject` V(200), `description` V(2000) N, `reported_at` DT, `reported_via` E, `current_employee_id` BI N FK→employee, `resolved_at` DT N, `resolution_remarks` V(1000) N, `closed_at` DT N |
| **complaint_assignment** (STD) | `complaint_id` FK, `employee_id` FK, `assigned_at` DT, `assigned_by` BI, `ended_at` DT N, `remarks` V(300) N |
| **complaint_history** (APP) | `complaint_id` FK, `from_status` E N, `to_status` E, `note` V(500) N |

## 10. Communication

| Table | Columns |
|---|---|
| **notification_template** (STD) | `code` V(60) U, `name` V(100), `purpose` V(30), `language` V(5), `body` V(1024), `provider_template_name` V(100) N, `provider_status` V(20) (DRAFT, SUBMITTED, APPROVED, REJECTED), `param_schema` J, `active` B(true) |
| **notification_rule** (STD) | `name` V(100), `purpose` V(30), `days_offset` I, `template_id` FK, `send_time` TIME, `active` B(true) |
| **notification_queue** (STD) | `business_key` V(150) U, `customer_id` BI N FK, `connection_id` BI N, `recipient_number` V(16), `template_id` FK, `parameters` J, `status` E, `attempts` I(0), `next_attempt_at` DT N, `scheduled_for` DT N, `last_error` V(500) N, `source_type` V(20) (RULE, INCIDENT, MANUAL, BATCH, RECEIPT), `source_id` BI N, `batch_id` BI N, `provider_message_id` V(100) N |
| **notification_log** (APP) | `queue_id` FK, `event` V(20) (ATTEMPT, ACCEPTED, FAILED, RELEASED, CANCELLED), `detail` V(500) N, `occurred_at` DT |
| **customer_notification_preference** (STD) | `customer_id` FK, `channel` V(20) default WHATSAPP, `opted_in` B, `source` E, `notes` V(300) N, `recorded_by` BI. U(customer_id, channel). Changes also written to `audit_log` |
| **message_batch** (STD) | `name` V(100), `purpose` V(30), `target_type` V(20), `target_json` J, `template_id` FK, `scheduled_at` DT N, `status` V(20), `total` I, `queued` I |

## 11. Network and Incidents

| Table | Columns |
|---|---|
| **network_incident** (STD) | `code` V(20) U, `title` V(200), `description` V(2000) N, `scope_type` E, `status` E, `start_at` DT, `expected_restore_at` DT N, `actual_restore_at` DT N, `assigned_employee_id` BI N FK, `resolution_remarks` V(1000) N |
| **incident_zone** | `incident_id` FK, `zone_id` FK. U(incident_id, zone_id) |
| **incident_customer** | `incident_id` FK, `connection_id` FK, `customer_id` FK, `outage_notified_at` DT N, `restoration_notified_at` DT N. U(incident_id, connection_id) |
| **incident_history** (APP) | `incident_id` FK, `from_status` E N, `to_status` E, `note` V(500) N |

## 12. Inventory

| Table | Columns |
|---|---|
| **inventory_item** (STD) | `code` V(20) U, `name` V(150), `category` E, `unit` V(10), `is_serialized` B(false), `low_stock_threshold` Q(0), `active` B(true) |
| **inventory_location** (STD) | `name` V(100) U, `location_type` V(20) (STORE, VEHICLE, OTHER), `active` B(true) |
| **equipment_unit** (STD) | `item_id` FK, `serial_number` V(64), `status` E, `location_id` BI N FK, `current_customer_id` BI N FK, `current_connection_id` BI N FK, `notes` V(300) N. U(item_id, serial_number) |
| **inventory_transaction** (APP) | `item_id` FK, `location_id` FK, `equipment_unit_id` BI N FK, `txn_type` E, `quantity_delta` Q (signed), `unit_cost` M N, `supplier` V(150) N, `reference_type` V(30) N, `reference_id` BI N, `reason` V(300) N, `posted_at` DT |
| **customer_equipment** (STD) | `customer_id` FK, `connection_id` FK, `equipment_unit_id` FK, `assigned_at` DT, `assigned_by` BI, `returned_at` DT N |
| **equipment_assignment_history** (APP) | `equipment_unit_id` FK, `event` V(20), `from_holder` V(100) N, `to_holder` V(100) N, `event_at` DT, `note` V(300) N |

Stock on hand per item/location = sum of `quantity_delta`. A unit assigned to a customer has exactly one open `customer_equipment` row (`returned_at` NULL).

## 13. Attachments (CR-001)

| Table | Columns |
|---|---|
| **attachment_category** (STD) | `code` V(40) U, `name` V(100), `allowed_types` V(100), `max_size_bytes` BI, `is_sensitive` B, `is_financial` B, `purge_delay_days` I N, `active` B(true) |
| **attachment** (STD) | `category_id` FK, `original_filename` V(255), `stored_filename` V(80) U, `relative_path` V(400), `content_type` V(60), `size_bytes` BI, `checksum_sha256` CHAR(64), `status` E, `description` V(300) N, `uploaded_by` BI FK, `uploaded_at` DT, `voided_by` BI N, `voided_at` DT N, `void_reason` V(500) N, `deleted_at` DT N, `purge_after` DT N |
| **attachment_link** | `attachment_id` FK, `entity_type` V(40), `entity_id` BI, `linked_at` DT, `linked_by` BI. U(attachment_id, entity_type, entity_id) |
| **attachment_access_log** (APP) | `attachment_id` FK, `user_id` BI, `action` V(20) (UPLOAD, VIEW, DOWNLOAD, VOID, DELETE), `occurred_at` DT |

Allowed `entity_type` values: PAYMENT, REFUND, CREDIT_NOTE, CUSTOMER, CONNECTION, INSTALLATION, COMPLAINT, INCIDENT, INVENTORY_TRANSACTION, EXPENSE, EMPLOYEE, USER, BUSINESS.

## 14. Operations, Backup, License

| Table | Columns |
|---|---|
| **scheduled_job_run** | `job_name` V(60), `period_key` V(50), `status` V(20), `scheduled_for` DT, `started_at` DT N, `finished_at` DT N, `result_summary` V(500) N, `error` T N. U(job_name, period_key) |
| **backup_history** | `backup_uid` CHAR(36) U, `backup_type` V(20), `started_at` DT, `finished_at` DT N, `status` V(20), `size_bytes` BI N, `file_name` V(200) N, `checksum_sha256` CHAR(64) N, `db_rows_total` BI N, `attachment_count` I N, `attachment_bytes` BI N, `app_version` V(30), `schema_version` V(30), `key_id` V(40) N, `verification` V(20), `verified_at` DT N, `local_path_ok` B, `external_copy_status` V(20) (NONE, PENDING, COPIED, FAILED), `external_copied_at` DT N, `protected` B(false), `error` V(1000) N |
| **restore_history** | `backup_uid` CHAR(36), `requested_by` BI, `started_at` DT, `finished_at` DT N, `status` E, `safety_backup_uid` CHAR(36) N, `reconciliation_summary` J N, `sequence_adjustments` J N, `rollback_available_until` DT N, `error` T N |
| **license_cache** (singleton) | `entitlement_json` T, `signature` T, `key_id` V(40), `license_id` V(64), `state` E, `last_validated_at` DT N, `grace_until` DT N, `expires_at` DT N, `last_server_time` DT N, `last_seen_clock` DT N, `fingerprint_hash` CHAR(64) N |
| **expense** (P2, STD) | `expense_date` D, `category` V(60), `description` V(300), `amount` M, `payee` V(150) N, `bill_number` V(60) N, `paid_via` V(30), `status` V(20) |
| **employee_attendance** (P2) | `employee_id` FK, `attendance_date` D, `status` V(20), `note` V(200) N. U(employee_id, attendance_date) |
| **employee_salary** (P2) | `employee_id` FK, `period` V(7), `amount` M, `paid_on` D N, `status` V(20) |
| Migration history | Created by Flyway |

## 15. Index Plan

| Table | Indexes |
|---|---|
| customer | code (U), phone, whatsapp_number, cnic, status, (full_name) prefix |
| customer_connection | code (U), (customer_id), (status), (zone_id), (package_id) |
| invoice | invoice_number (U), recurring_key (U), (customer_id, status), (due_date, status), (period_start) |
| payment | idempotency_key (U), (customer_id, received_at), (method_id, received_at), transaction_reference_norm, (status) |
| payment_allocation | (payment_id), (invoice_id) |
| customer_ledger | (customer_id, posted_at, id), (reference_type, reference_id) |
| receipt | receipt_number (U), payment_id (U) |
| notification_queue | business_key (U), (status, next_attempt_at), (customer_id) |
| complaint | (status, current_employee_id), (customer_id), code (U) |
| network_incident | (status), code (U) |
| incident_customer | (incident_id), (connection_id) |
| equipment_unit | (item_id, serial_number) U, (status), (current_customer_id) |
| inventory_transaction | (item_id, location_id, posted_at) |
| attachment | (checksum_sha256), (status), stored_filename (U) |
| attachment_link | (entity_type, entity_id) |
| audit_log | (occurred_at), (user_id, occurred_at), (entity_type, entity_id) |
| login_history | (user_id, occurred_at) |
| user_session | token_hash (U), (user_id), (ended_at) |
| scheduled_job_run | (job_name, period_key) U |

Add an index only when a listed query uses it. Check query plans on a 10,000-customer test data set. Search by name uses prefix match; leading-wildcard search is not supported on large tables.

## 16. Integrity Rules Added to DOC-07 §8

| ID | Rule |
|---|---|
| FIN-15 | A ledger entry has either a debit or a credit greater than zero, never both and never zero |
| FIN-16 | Every ledger entry has an `entry_group` linking all entries of one business operation |
| FIN-17 | `invoice.paid_amount` equals the sum of ACTIVE allocations. `credited_amount` equals the sum of credit notes. A daily reconciliation job verifies both |
| FIN-18 | `customer_balance.net_balance` equals the ledger sum. Mismatch raises a health warning and an audit entry |
| FIN-19 | A payment's ACTIVE allocations never exceed its amount. Unallocated amount = amount − active allocations (customer credit) |
| FIN-20 | Receipt `snapshot_json` is never updated |

## 17. Backup Data Structure (summary for DOC-08)

Archive layout before encryption: `manifest` (JSON, DOC-08 §5.1), `database/dump` (logical dump of the application schema), `attachments/` (same relative paths as `attachment.relative_path`), `checksums` (SHA-256 per component and per attachment). Excluded: thumbnails, logs, secrets. Encrypted container header (plain): magic, format version, key ID, wrapped data key, algorithm, chunk size.

## 18. Open Items

| ID | Item |
|---|---|
| DD-01 | If Q-02 chooses invoice-per-customer, add `connection_id` to `invoice_detail` and base recurring uniqueness on customer + period |
| DD-02 | CNIC storage form (plain vs application-encrypted) per DOC-15 |
| DD-03 | Whether `customer_balance` stays cached or is derived on demand (cached is the default) |
