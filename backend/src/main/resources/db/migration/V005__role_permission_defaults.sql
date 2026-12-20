CREATE TABLE role_permission_default (
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    data_scope VARCHAR(20) NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permission_default_role FOREIGN KEY (role_id) REFERENCES role (id),
    CONSTRAINT fk_role_permission_default_permission FOREIGN KEY (permission_id) REFERENCES permission (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO role_permission_default (role_id, permission_id, data_scope)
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
