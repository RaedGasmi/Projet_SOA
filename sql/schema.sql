CREATE DATABASE IF NOT EXISTS parkingflow
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE parkingflow;

DROP TABLE IF EXISTS parking_ticket;
DROP TABLE IF EXISTS vehicle;
DROP TABLE IF EXISTS parking_spot;

CREATE TABLE parking_spot (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  code        VARCHAR(10)  NOT NULL,
  type        VARCHAR(20)  NOT NULL,
  hourly_rate DECIMAL(6,2) NOT NULL,
  status      VARCHAR(20)  NOT NULL DEFAULT 'AVAILABLE',
  CONSTRAINT uk_spot_code    UNIQUE (code),
  CONSTRAINT ck_spot_code    CHECK (REGEXP_LIKE(code, '^[A-Z]-[0-9]{2}$', 'c')),
  CONSTRAINT ck_spot_type    CHECK (type   IN ('STANDARD','ELECTRIC','PMR','VIP')),
  CONSTRAINT ck_spot_status  CHECK (status IN ('AVAILABLE','OCCUPIED','MAINTENANCE')),
  CONSTRAINT ck_spot_rate    CHECK (hourly_rate >= 0.50)
) ENGINE=InnoDB;

CREATE TABLE vehicle (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  license_plate    VARCHAR(20) NOT NULL,
  vehicle_type     VARCHAR(20) NOT NULL,
  has_subscription BOOLEAN     NOT NULL DEFAULT FALSE,
  CONSTRAINT uk_vehicle_plate UNIQUE (license_plate),
  CONSTRAINT ck_vehicle_plate CHECK (REGEXP_LIKE(license_plate, '^[0-9]{1,3}-TUN-[0-9]{1,4}$', 'c')),
  CONSTRAINT ck_vehicle_type  CHECK (vehicle_type IN ('CAR','ELECTRIC_CAR','MOTORCYCLE'))
) ENGINE=InnoDB;

CREATE TABLE parking_ticket (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  spot_id     BIGINT       NOT NULL,
  vehicle_id  BIGINT       NOT NULL,
  entry_time  DATETIME     NOT NULL,
  exit_time   DATETIME     NULL,
  amount_paid DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN',

  -- Generated columns: at most one OPEN ticket per spot and per vehicle
  open_spot_id    BIGINT AS (CASE WHEN status = 'OPEN' THEN spot_id    END) STORED,
  open_vehicle_id BIGINT AS (CASE WHEN status = 'OPEN' THEN vehicle_id END) STORED,

  CONSTRAINT fk_ticket_spot    FOREIGN KEY (spot_id)    REFERENCES parking_spot(id) ON DELETE RESTRICT,
  CONSTRAINT fk_ticket_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicle(id)      ON DELETE RESTRICT,
  CONSTRAINT uk_one_open_per_spot    UNIQUE (open_spot_id),
  CONSTRAINT uk_one_open_per_vehicle UNIQUE (open_vehicle_id),
  CONSTRAINT ck_ticket_status CHECK (status IN ('OPEN','CLOSED','CANCELLED')),
  CONSTRAINT ck_ticket_dates  CHECK (exit_time IS NULL OR exit_time >= entry_time),
  CONSTRAINT ck_ticket_amount CHECK (amount_paid >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_ticket_status ON parking_ticket(status);
