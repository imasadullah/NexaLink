CREATE TABLE employee (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    code VARCHAR(20) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(15) NULL,
    cnic CHAR(13) NULL,
    address VARCHAR(300) NULL,
    designation VARCHAR(100) NOT NULL,
    department VARCHAR(100) NULL,
    joining_date DATE NOT NULL,
    salary DECIMAL(14,2) NULL,
    status VARCHAR(20) NOT NULL,
    remarks VARCHAR(1000) NULL,
    created_at DATETIME(3) NOT NULL,
    created_by BIGINT NULL,
    updated_at DATETIME(3) NOT NULL,
    updated_by BIGINT NULL,
    version INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_employee_public_id UNIQUE (public_id),
    CONSTRAINT uq_employee_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    username VARCHAR(32) NOT NULL,
    username_normalized VARCHAR(32) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(15) NULL,
    email VARCHAR(150) NULL,
    password_hash VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    must_change_password BOOLEAN NOT NULL DEFAULT TRUE,
    failed_attempts INT NOT NULL DEFAULT 0,
    locked_until DATETIME(3) NULL,
    last_login_at DATETIME(3) NULL,
    employee_id BIGINT NULL,
    role_version INT NOT NULL DEFAULT 1,
    password_changed_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    created_by BIGINT NULL,
    updated_at DATETIME(3) NOT NULL,
    updated_by BIGINT NULL,
    version INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_app_user_public_id UNIQUE (public_id),
    CONSTRAINT uq_app_user_username_normalized UNIQUE (username_normalized),
    CONSTRAINT uq_app_user_employee UNIQUE (employee_id),
    CONSTRAINT fk_app_user_employee FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    name VARCHAR(80) NOT NULL,
    description VARCHAR(300) NULL,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    is_protected BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL,
    created_by BIGINT NULL,
    updated_at DATETIME(3) NOT NULL,
    updated_by BIGINT NULL,
    version INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_role_public_id UNIQUE (public_id),
    CONSTRAINT uq_role_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE permission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(80) NOT NULL,
    area VARCHAR(40) NOT NULL,
    description VARCHAR(300) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_permission_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE role_permission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    data_scope VARCHAR(20) NOT NULL DEFAULT 'ALL',
    PRIMARY KEY (id),
    CONSTRAINT uq_role_permission UNIQUE (role_id, permission_id),
    CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES role (id),
    CONSTRAINT fk_role_permission_permission FOREIGN KEY (permission_id) REFERENCES permission (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    assigned_at DATETIME(3) NOT NULL,
    assigned_by BIGINT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_user_role UNIQUE (user_id, role_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES role (id),
    CONSTRAINT fk_user_role_assigned_by FOREIGN KEY (assigned_by) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_session (
    id BIGINT NOT NULL AUTO_INCREMENT,
    token_hash CHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    last_activity_at DATETIME(3) NOT NULL,
    idle_expires_at DATETIME(3) NOT NULL,
    absolute_expires_at DATETIME(3) NOT NULL,
    ended_at DATETIME(3) NULL,
    end_reason VARCHAR(30) NULL,
    user_agent VARCHAR(300) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_user_session_token_hash UNIQUE (token_hash),
    INDEX idx_user_session_user_active (user_id, ended_at),
    CONSTRAINT fk_user_session_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE credential_reset (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    reset_type VARCHAR(20) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    issued_at DATETIME(3) NOT NULL,
    expires_at DATETIME(3) NULL,
    used_at DATETIME(3) NULL,
    issued_by BIGINT NULL,
    PRIMARY KEY (id),
    INDEX idx_credential_reset_user (user_id),
    CONSTRAINT fk_credential_reset_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT fk_credential_reset_issuer FOREIGN KEY (issued_by) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE password_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    changed_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_password_history_user_changed (user_id, changed_at),
    CONSTRAINT fk_password_history_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE login_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username_attempted VARCHAR(32) NOT NULL,
    user_id BIGINT NULL,
    result VARCHAR(20) NOT NULL,
    reason VARCHAR(100) NULL,
    session_id BIGINT NULL,
    occurred_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_login_history_user_occurred (user_id, occurred_at),
    INDEX idx_login_history_username_occurred (username_attempted, occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    occurred_at DATETIME(3) NOT NULL,
    user_id BIGINT NULL,
    username VARCHAR(32) NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(60) NULL,
    entity_id VARCHAR(64) NULL,
    summary VARCHAR(1000) NOT NULL,
    details JSON NULL,
    result VARCHAR(20) NOT NULL,
    correlation_id CHAR(36) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_audit_log_occurred (occurred_at),
    INDEX idx_audit_log_user_occurred (user_id, occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE approval_request (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    request_type VARCHAR(40) NOT NULL,
    target_type VARCHAR(40) NOT NULL,
    target_id BIGINT NOT NULL,
    payload JSON NOT NULL,
    reason VARCHAR(500) NOT NULL,
    requested_by BIGINT NOT NULL,
    requested_at DATETIME(3) NOT NULL,
    status VARCHAR(20) NOT NULL,
    decided_by BIGINT NULL,
    decided_at DATETIME(3) NULL,
    decision_reason VARCHAR(500) NULL,
    created_at DATETIME(3) NOT NULL,
    created_by BIGINT NULL,
    updated_at DATETIME(3) NOT NULL,
    updated_by BIGINT NULL,
    version INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_approval_request_public_id UNIQUE (public_id),
    INDEX idx_approval_request_status_requested (status, requested_at),
    CONSTRAINT fk_approval_request_requester FOREIGN KEY (requested_by) REFERENCES app_user (id),
    CONSTRAINT fk_approval_request_decider FOREIGN KEY (decided_by) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO role (public_id, name, description, is_system, is_protected, active, created_at, updated_at) VALUES
(UUID(), 'ISP Owner', NULL, TRUE, TRUE, TRUE, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)),
(UUID(), 'Manager', NULL, TRUE, FALSE, TRUE, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)),
(UUID(), 'Installation Technician', NULL, TRUE, FALSE, TRUE, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)),
(UUID(), 'Network Technician', NULL, TRUE, FALSE, TRUE, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)),
(UUID(), 'Customer Support', NULL, TRUE, FALSE, TRUE, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)),
(UUID(), 'Cashier / Accountant', NULL, TRUE, FALSE, TRUE, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3));

INSERT INTO permission (code, area, description) VALUES
('dashboard.view', 'dashboard', NULL),
('customer.view', 'customer', NULL),
('customer.create', 'customer', NULL),
('customer.update', 'customer', NULL),
('customer.delete', 'customer', NULL),
('customer.import', 'customer', NULL),
('customer.document.view', 'customer', NULL),
('customer.document.upload', 'customer', NULL),
('connection.view', 'connection', NULL),
('connection.create', 'connection', NULL),
('connection.update', 'connection', NULL),
('connection.suspend', 'connection', NULL),
('connection.reactivate', 'connection', NULL),
('connection.terminate', 'connection', NULL),
('connection.package_change', 'connection', NULL),
('employee.view', 'employee', NULL),
('employee.manage', 'employee', NULL),
('employee.salary.view', 'employee', NULL),
('employee.document.view', 'employee', NULL),
('employee.document.upload', 'employee', NULL),
('package.view', 'package', NULL),
('package.manage', 'package', NULL),
('charge.view', 'charge', NULL),
('charge.manage', 'charge', NULL),
('installation.view', 'installation', NULL),
('installation.create', 'installation', NULL),
('installation.assign', 'installation', NULL),
('installation.update', 'installation', NULL),
('installation.complete', 'installation', NULL),
('installation.cancel', 'installation', NULL),
('billing.view', 'billing', NULL),
('billing.create', 'billing', NULL),
('billing.run', 'billing', NULL),
('billing.adjust', 'billing', NULL),
('invoice.cancel', 'invoice', NULL),
('invoice.cancel.request', 'invoice', NULL),
('billing.settings.manage', 'billing', NULL),
('payment.view', 'payment', NULL),
('payment.create', 'payment', NULL),
('payment.reverse', 'payment', NULL),
('payment.reverse.request', 'payment', NULL),
('payment.refund', 'payment', NULL),
('payment.refund.request', 'payment', NULL),
('payment.proof.view', 'payment', NULL),
('payment.proof.upload', 'payment', NULL),
('payment.proof.override', 'payment', NULL),
('payment.verify', 'payment', NULL),
('ledger.view', 'ledger', NULL),
('receipt.view', 'receipt', NULL),
('receipt.print', 'receipt', NULL),
('receipt.reprint', 'receipt', NULL),
('approval.decide', 'approval', NULL),
('complaint.view', 'complaint', NULL),
('complaint.create', 'complaint', NULL),
('complaint.assign', 'complaint', NULL),
('complaint.update', 'complaint', NULL),
('complaint.resolve', 'complaint', NULL),
('complaint.close', 'complaint', NULL),
('complaint.reopen', 'complaint', NULL),
('complaint.cancel', 'complaint', NULL),
('communication.view', 'communication', NULL),
('communication.send', 'communication', NULL),
('communication.manage', 'communication', NULL),
('communication.settings.manage', 'communication', NULL),
('network.view', 'network', NULL),
('network.manage', 'network', NULL),
('incident.create', 'incident', NULL),
('incident.update', 'incident', NULL),
('incident.resolve', 'incident', NULL),
('incident.notify', 'incident', NULL),
('inventory.view', 'inventory', NULL),
('inventory.manage', 'inventory', NULL),
('inventory.transact', 'inventory', NULL),
('inventory.adjust', 'inventory', NULL),
('inventory.assign', 'inventory', NULL),
('expense.view', 'expense', NULL),
('expense.create', 'expense', NULL),
('expense.manage', 'expense', NULL),
('reports.view', 'reports', NULL),
('reports.export', 'reports', NULL),
('reports.financial', 'reports', NULL),
('attachment.view', 'attachment', NULL),
('attachment.upload', 'attachment', NULL),
('attachment.delete', 'attachment', NULL),
('attachment.void', 'attachment', NULL),
('attachment.settings.manage', 'attachment', NULL),
('settings.view', 'settings', NULL),
('settings.manage', 'settings', NULL),
('settings.branding.manage', 'settings', NULL),
('user.view', 'user', NULL),
('user.manage', 'user', NULL),
('role.manage', 'role', NULL),
('session.manage', 'session', NULL),
('audit.view', 'audit', NULL),
('backup.view', 'backup', NULL),
('backup.create', 'backup', NULL),
('backup.restore', 'backup', NULL),
('backup.export', 'backup', NULL),
('backup.settings.manage', 'backup', NULL),
('license.view', 'license', NULL),
('license.manage', 'license', NULL),
('system.health.view', 'system', NULL),
('system.logs.view', 'system', NULL);

INSERT INTO role_permission (role_id, permission_id, data_scope)
SELECT r.id, p.id, g.data_scope
FROM (
    SELECT role_name, permission_code, data_scope FROM (
        SELECT 'ISP Owner', 'dashboard.view', 'ALL' UNION ALL
        SELECT 'Manager', 'dashboard.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'dashboard.view', 'ALL' UNION ALL
        SELECT 'Network Technician', 'dashboard.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'dashboard.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'dashboard.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'customer.view', 'ALL' UNION ALL
        SELECT 'Manager', 'customer.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'customer.view', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'customer.view', 'ASSIGNED' UNION ALL
        SELECT 'Customer Support', 'customer.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'customer.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'customer.create', 'ALL' UNION ALL
        SELECT 'Manager', 'customer.create', 'ALL' UNION ALL
        SELECT 'Customer Support', 'customer.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'customer.update', 'ALL' UNION ALL
        SELECT 'Manager', 'customer.update', 'ALL' UNION ALL
        SELECT 'Customer Support', 'customer.update', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'customer.delete', 'ALL' UNION ALL
        SELECT 'Manager', 'customer.delete', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'customer.import', 'ALL' UNION ALL
        SELECT 'Manager', 'customer.import', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'customer.document.view', 'ALL' UNION ALL
        SELECT 'Manager', 'customer.document.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'customer.document.upload', 'ALL' UNION ALL
        SELECT 'Manager', 'customer.document.upload', 'ALL' UNION ALL
        SELECT 'Customer Support', 'customer.document.upload', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'connection.view', 'ALL' UNION ALL
        SELECT 'Manager', 'connection.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'connection.view', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'connection.view', 'ASSIGNED' UNION ALL
        SELECT 'Customer Support', 'connection.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'connection.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'connection.create', 'ALL' UNION ALL
        SELECT 'Manager', 'connection.create', 'ALL' UNION ALL
        SELECT 'Customer Support', 'connection.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'connection.update', 'ALL' UNION ALL
        SELECT 'Manager', 'connection.update', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'connection.suspend', 'ALL' UNION ALL
        SELECT 'Manager', 'connection.suspend', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'connection.reactivate', 'ALL' UNION ALL
        SELECT 'Manager', 'connection.reactivate', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'connection.terminate', 'ALL' UNION ALL
        SELECT 'Manager', 'connection.terminate', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'connection.package_change', 'ALL' UNION ALL
        SELECT 'Manager', 'connection.package_change', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'employee.view', 'ALL' UNION ALL
        SELECT 'Manager', 'employee.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'employee.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'employee.salary.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'employee.document.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'employee.document.upload', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'package.view', 'ALL' UNION ALL
        SELECT 'Manager', 'package.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'package.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'package.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'package.manage', 'ALL' UNION ALL
        SELECT 'Manager', 'package.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'charge.view', 'ALL' UNION ALL
        SELECT 'Manager', 'charge.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'charge.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'charge.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'charge.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'charge.manage', 'ALL' UNION ALL
        SELECT 'Manager', 'charge.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'installation.view', 'ALL' UNION ALL
        SELECT 'Manager', 'installation.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'installation.view', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'installation.view', 'ASSIGNED' UNION ALL
        SELECT 'Customer Support', 'installation.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'installation.create', 'ALL' UNION ALL
        SELECT 'Manager', 'installation.create', 'ALL' UNION ALL
        SELECT 'Customer Support', 'installation.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'installation.assign', 'ALL' UNION ALL
        SELECT 'Manager', 'installation.assign', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'installation.update', 'ALL' UNION ALL
        SELECT 'Manager', 'installation.update', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'installation.update', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'installation.update', 'ASSIGNED' UNION ALL
        SELECT 'ISP Owner', 'installation.complete', 'ALL' UNION ALL
        SELECT 'Manager', 'installation.complete', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'installation.complete', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'installation.complete', 'ASSIGNED' UNION ALL
        SELECT 'ISP Owner', 'installation.cancel', 'ALL' UNION ALL
        SELECT 'Manager', 'installation.cancel', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'billing.view', 'ALL' UNION ALL
        SELECT 'Manager', 'billing.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'billing.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'billing.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'billing.create', 'ALL' UNION ALL
        SELECT 'Manager', 'billing.create', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'billing.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'billing.run', 'ALL' UNION ALL
        SELECT 'Manager', 'billing.run', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'billing.adjust', 'ALL' UNION ALL
        SELECT 'Manager', 'billing.adjust', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'invoice.cancel', 'ALL' UNION ALL
        SELECT 'Manager', 'invoice.cancel', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'invoice.cancel.request', 'ALL' UNION ALL
        SELECT 'Manager', 'invoice.cancel.request', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'invoice.cancel.request', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'billing.settings.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.view', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'payment.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'payment.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.create', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.create', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'payment.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.reverse', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.reverse', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.reverse.request', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.reverse.request', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'payment.reverse.request', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.refund', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.refund', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.refund.request', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.refund.request', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'payment.refund.request', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.proof.view', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.proof.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'payment.proof.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.proof.upload', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.proof.upload', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'payment.proof.upload', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.proof.override', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.proof.override', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'payment.verify', 'ALL' UNION ALL
        SELECT 'Manager', 'payment.verify', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'ledger.view', 'ALL' UNION ALL
        SELECT 'Manager', 'ledger.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'ledger.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'ledger.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'receipt.view', 'ALL' UNION ALL
        SELECT 'Manager', 'receipt.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'receipt.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'receipt.print', 'ALL' UNION ALL
        SELECT 'Manager', 'receipt.print', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'receipt.print', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'receipt.reprint', 'ALL' UNION ALL
        SELECT 'Manager', 'receipt.reprint', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'receipt.reprint', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'approval.decide', 'ALL' UNION ALL
        SELECT 'Manager', 'approval.decide', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'complaint.view', 'ALL' UNION ALL
        SELECT 'Manager', 'complaint.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'complaint.view', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'complaint.view', 'ASSIGNED' UNION ALL
        SELECT 'Customer Support', 'complaint.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'complaint.create', 'ALL' UNION ALL
        SELECT 'Manager', 'complaint.create', 'ALL' UNION ALL
        SELECT 'Customer Support', 'complaint.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'complaint.assign', 'ALL' UNION ALL
        SELECT 'Manager', 'complaint.assign', 'ALL' UNION ALL
        SELECT 'Customer Support', 'complaint.assign', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'complaint.update', 'ALL' UNION ALL
        SELECT 'Manager', 'complaint.update', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'complaint.update', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'complaint.update', 'ASSIGNED' UNION ALL
        SELECT 'Customer Support', 'complaint.update', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'complaint.resolve', 'ALL' UNION ALL
        SELECT 'Manager', 'complaint.resolve', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'complaint.resolve', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'complaint.resolve', 'ASSIGNED' UNION ALL
        SELECT 'ISP Owner', 'complaint.close', 'ALL' UNION ALL
        SELECT 'Manager', 'complaint.close', 'ALL' UNION ALL
        SELECT 'Customer Support', 'complaint.close', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'complaint.reopen', 'ALL' UNION ALL
        SELECT 'Manager', 'complaint.reopen', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'complaint.cancel', 'ALL' UNION ALL
        SELECT 'Manager', 'complaint.cancel', 'ALL' UNION ALL
        SELECT 'Customer Support', 'complaint.cancel', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'communication.view', 'ALL' UNION ALL
        SELECT 'Manager', 'communication.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'communication.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'communication.send', 'ALL' UNION ALL
        SELECT 'Manager', 'communication.send', 'ALL' UNION ALL
        SELECT 'Customer Support', 'communication.send', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'communication.manage', 'ALL' UNION ALL
        SELECT 'Manager', 'communication.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'communication.settings.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'network.view', 'ALL' UNION ALL
        SELECT 'Manager', 'network.view', 'ALL' UNION ALL
        SELECT 'Network Technician', 'network.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'network.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'network.manage', 'ALL' UNION ALL
        SELECT 'Manager', 'network.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'incident.create', 'ALL' UNION ALL
        SELECT 'Manager', 'incident.create', 'ALL' UNION ALL
        SELECT 'Network Technician', 'incident.create', 'ALL' UNION ALL
        SELECT 'Customer Support', 'incident.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'incident.update', 'ALL' UNION ALL
        SELECT 'Manager', 'incident.update', 'ALL' UNION ALL
        SELECT 'Network Technician', 'incident.update', 'ASSIGNED' UNION ALL
        SELECT 'ISP Owner', 'incident.resolve', 'ALL' UNION ALL
        SELECT 'Manager', 'incident.resolve', 'ALL' UNION ALL
        SELECT 'Network Technician', 'incident.resolve', 'ASSIGNED' UNION ALL
        SELECT 'ISP Owner', 'incident.notify', 'ALL' UNION ALL
        SELECT 'Manager', 'incident.notify', 'ALL' UNION ALL
        SELECT 'Customer Support', 'incident.notify', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'inventory.view', 'ALL' UNION ALL
        SELECT 'Manager', 'inventory.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'inventory.view', 'ALL' UNION ALL
        SELECT 'Network Technician', 'inventory.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'inventory.manage', 'ALL' UNION ALL
        SELECT 'Manager', 'inventory.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'inventory.transact', 'ALL' UNION ALL
        SELECT 'Manager', 'inventory.transact', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'inventory.transact', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'inventory.transact', 'ASSIGNED' UNION ALL
        SELECT 'ISP Owner', 'inventory.adjust', 'ALL' UNION ALL
        SELECT 'Manager', 'inventory.adjust', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'inventory.assign', 'ALL' UNION ALL
        SELECT 'Manager', 'inventory.assign', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'inventory.assign', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'inventory.assign', 'ASSIGNED' UNION ALL
        SELECT 'ISP Owner', 'expense.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'expense.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'expense.create', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'expense.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'expense.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'reports.view', 'ALL' UNION ALL
        SELECT 'Manager', 'reports.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'reports.view', 'ALL' UNION ALL
        SELECT 'Network Technician', 'reports.view', 'ALL' UNION ALL
        SELECT 'Customer Support', 'reports.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'reports.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'reports.export', 'ALL' UNION ALL
        SELECT 'Manager', 'reports.export', 'ALL' UNION ALL
        SELECT 'Customer Support', 'reports.export', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'reports.export', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'reports.financial', 'ALL' UNION ALL
        SELECT 'Manager', 'reports.financial', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'reports.financial', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'attachment.view', 'ALL' UNION ALL
        SELECT 'Manager', 'attachment.view', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'attachment.view', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'attachment.view', 'ASSIGNED' UNION ALL
        SELECT 'Customer Support', 'attachment.view', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'attachment.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'attachment.upload', 'ALL' UNION ALL
        SELECT 'Manager', 'attachment.upload', 'ALL' UNION ALL
        SELECT 'Installation Technician', 'attachment.upload', 'ASSIGNED' UNION ALL
        SELECT 'Network Technician', 'attachment.upload', 'ASSIGNED' UNION ALL
        SELECT 'Customer Support', 'attachment.upload', 'ALL' UNION ALL
        SELECT 'Cashier / Accountant', 'attachment.upload', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'attachment.delete', 'ALL' UNION ALL
        SELECT 'Manager', 'attachment.delete', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'attachment.void', 'ALL' UNION ALL
        SELECT 'Manager', 'attachment.void', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'attachment.settings.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'settings.view', 'ALL' UNION ALL
        SELECT 'Manager', 'settings.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'settings.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'settings.branding.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'user.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'user.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'role.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'session.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'audit.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'backup.view', 'ALL' UNION ALL
        SELECT 'Manager', 'backup.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'backup.create', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'backup.restore', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'backup.export', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'backup.settings.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'license.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'license.manage', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'system.health.view', 'ALL' UNION ALL
        SELECT 'Manager', 'system.health.view', 'ALL' UNION ALL
        SELECT 'ISP Owner', 'system.logs.view', 'ALL'
    ) AS seed(role_name, permission_code, data_scope)
) AS g
JOIN role r ON r.name = g.role_name
JOIN permission p ON p.code = g.permission_code;
