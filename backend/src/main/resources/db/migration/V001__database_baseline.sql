CREATE TABLE business (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    singleton_key TINYINT NOT NULL DEFAULT 1,
    name VARCHAR(200) NOT NULL,
    legal_name VARCHAR(200) NULL,
    phone VARCHAR(20) NULL,
    email VARCHAR(150) NULL,
    timezone VARCHAR(50) NOT NULL,
    currency CHAR(3) NOT NULL,
    license_business_id VARCHAR(64) NULL,
    deployment_id CHAR(36) NOT NULL,
    initialized_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    created_by BIGINT NULL,
    updated_at DATETIME(3) NOT NULL,
    updated_by BIGINT NULL,
    version INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_business_public_id UNIQUE (public_id),
    CONSTRAINT uq_business_singleton UNIQUE (singleton_key),
    CONSTRAINT uq_business_license_id UNIQUE (license_business_id),
    CONSTRAINT uq_business_deployment_id UNIQUE (deployment_id),
    CONSTRAINT chk_business_singleton CHECK (singleton_key = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_setting (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    setting_key VARCHAR(100) NOT NULL,
    setting_value VARCHAR(1000) NOT NULL,
    value_type VARCHAR(20) NOT NULL,
    description VARCHAR(300) NULL,
    created_at DATETIME(3) NOT NULL,
    created_by BIGINT NULL,
    updated_at DATETIME(3) NOT NULL,
    updated_by BIGINT NULL,
    version INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_business_setting_public_id UNIQUE (public_id),
    CONSTRAINT uq_business_setting_key UNIQUE (setting_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE system_setting (
    id BIGINT NOT NULL AUTO_INCREMENT,
    public_id CHAR(36) NOT NULL,
    setting_key VARCHAR(100) NOT NULL,
    setting_value VARCHAR(1000) NOT NULL,
    value_type VARCHAR(20) NOT NULL,
    description VARCHAR(300) NULL,
    created_at DATETIME(3) NOT NULL,
    created_by BIGINT NULL,
    updated_at DATETIME(3) NOT NULL,
    updated_by BIGINT NULL,
    version INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_system_setting_public_id UNIQUE (public_id),
    CONSTRAINT uq_system_setting_key UNIQUE (setting_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE application_configuration (
    config_key VARCHAR(100) NOT NULL,
    config_value VARCHAR(1000) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    updated_by BIGINT NULL,
    PRIMARY KEY (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE number_sequence (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sequence_key VARCHAR(50) NOT NULL,
    prefix VARCHAR(10) NOT NULL,
    padding TINYINT NOT NULL,
    next_value BIGINT NOT NULL,
    reset_policy VARCHAR(10) NOT NULL DEFAULT 'NONE',
    last_reset_year INT NULL,
    version INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uq_number_sequence_key UNIQUE (sequence_key),
    CONSTRAINT chk_number_sequence_padding CHECK (padding BETWEEN 1 AND 18),
    CONSTRAINT chk_number_sequence_value CHECK (next_value > 0),
    CONSTRAINT chk_number_sequence_policy CHECK (reset_policy IN ('NONE', 'YEARLY'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE idempotency_key (
    id BIGINT NOT NULL AUTO_INCREMENT,
    idem_key CHAR(36) NOT NULL,
    operation VARCHAR(60) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    result_type VARCHAR(40) NOT NULL,
    result_id BIGINT NULL,
    user_id BIGINT NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_idempotency_key UNIQUE (idem_key),
    INDEX idx_idempotency_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
