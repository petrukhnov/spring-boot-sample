CREATE TABLE equipment_pool (
    id UUID NOT NULL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(32) NOT NULL,
    CONSTRAINT uk_equipment_pool_name UNIQUE (name),
    CONSTRAINT ck_equipment_pool_status CHECK (status IN ('ACTIVE', 'OFFBOARDED'))
);

CREATE TABLE equipment_instance (
    id UUID NOT NULL PRIMARY KEY,
    pool_id UUID NOT NULL REFERENCES equipment_pool(id) ON DELETE RESTRICT,
    name VARCHAR(150) NOT NULL,
    status VARCHAR(32) NOT NULL,
    CONSTRAINT uk_equipment_instance_pool_name UNIQUE (pool_id, name),
    CONSTRAINT ck_equipment_instance_status CHECK (status IN ('ACTIVE', 'OFFBOARDED', 'INUSE', 'RETURNED'))
);

CREATE TABLE reservation (
    id UUID NOT NULL PRIMARY KEY,
    owner_id UUID NOT NULL,
    pool_id UUID NOT NULL REFERENCES equipment_pool(id) ON DELETE RESTRICT,
    quantity INTEGER NOT NULL,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL,
    CONSTRAINT ck_reservation_quantity CHECK (quantity > 0),
    CONSTRAINT ck_reservation_interval CHECK (starts_at < ends_at),
    CONSTRAINT ck_reservation_status CHECK (status IN ('CONFIRMED', 'CANCELLED'))
);

CREATE INDEX ix_reservation_pool_status_interval ON reservation (pool_id, status, starts_at, ends_at);
CREATE INDEX ix_reservation_owner_starts_at ON reservation (owner_id, starts_at DESC);

CREATE TABLE maintenance_window (
    id UUID NOT NULL PRIMARY KEY,
    equipment_id UUID NOT NULL REFERENCES equipment_instance(id) ON DELETE RESTRICT,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reason VARCHAR(500),
    CONSTRAINT ck_maintenance_window_interval CHECK (starts_at < ends_at)
);

CREATE INDEX ix_maintenance_window_equipment_interval ON maintenance_window (equipment_id, starts_at, ends_at);

CREATE TABLE impact_outbox_event (
    id UUID NOT NULL PRIMARY KEY,
    pool_id UUID NOT NULL REFERENCES equipment_pool(id) ON DELETE RESTRICT,
    resource_id UUID NOT NULL,
    change_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    available_at TIMESTAMP WITH TIME ZONE NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(2000),
    completed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT ck_impact_outbox_change_type CHECK (change_type IN ('POOL_OFFBOARDED', 'INSTANCE_OFFBOARDED', 'MAINTENANCE_CREATED')),
    CONSTRAINT ck_impact_outbox_status CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED')),
    CONSTRAINT ck_impact_outbox_attempt_count CHECK (attempt_count >= 0)
);

CREATE INDEX ix_impact_outbox_status_available ON impact_outbox_event (status, available_at);

CREATE TABLE user_notification (
    id UUID NOT NULL PRIMARY KEY,
    owner_id UUID NOT NULL,
    source_event_id UUID NOT NULL REFERENCES impact_outbox_event(id) ON DELETE RESTRICT,
    reservation_id UUID NOT NULL REFERENCES reservation(id) ON DELETE RESTRICT,
    title VARCHAR(150) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_user_notification_event_owner UNIQUE (source_event_id, owner_id)
);

CREATE INDEX ix_user_notification_owner_created ON user_notification (owner_id, created_at DESC);

CREATE TABLE notification_delivery_outbox (
    id UUID NOT NULL PRIMARY KEY,
    notification_id UUID NOT NULL REFERENCES user_notification(id) ON DELETE RESTRICT,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    available_at TIMESTAMP WITH TIME ZONE NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(2000),
    completed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_notification_delivery_notification UNIQUE (notification_id),
    CONSTRAINT ck_notification_delivery_status CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED')),
    CONSTRAINT ck_notification_delivery_attempt_count CHECK (attempt_count >= 0)
);

CREATE INDEX ix_notification_delivery_status_available ON notification_delivery_outbox (status, available_at);



INSERT INTO equipment_pool (id, name, description, status) VALUES
                                                                         ('10000000-0000-4000-8000-000000000001', 'Hammers', 'Hand tools for general use.', 'ACTIVE'),
                                                                         ('10000000-0000-4000-8000-000000000002', 'Drills', 'Cordless drills and accessories.', 'ACTIVE'),
                                                                         ('10000000-0000-4000-8000-000000000003', 'Cameras', 'Cameras for field documentation.', 'ACTIVE');

INSERT INTO equipment_instance (id, pool_id, name, status) VALUES
                                                                         ('10000000-0000-4000-8000-000000000101', '10000000-0000-4000-8000-000000000001', 'hammer1', 'ACTIVE'),
                                                                         ('10000000-0000-4000-8000-000000000102', '10000000-0000-4000-8000-000000000001', 'hammer2', 'ACTIVE'),
                                                                         ('10000000-0000-4000-8000-000000000201', '10000000-0000-4000-8000-000000000002', 'drill1', 'ACTIVE'),
                                                                         ('10000000-0000-4000-8000-000000000202', '10000000-0000-4000-8000-000000000002', 'drill2', 'ACTIVE'),
                                                                         ('10000000-0000-4000-8000-000000000301', '10000000-0000-4000-8000-000000000003', 'camera1', 'ACTIVE');

INSERT INTO reservation (id, owner_id, pool_id, quantity, starts_at, ends_at, status) VALUES
                                                                                                    (
                                                                                                        '20000000-0000-4000-8000-000000000001',
                                                                                                        '00000000-0000-4000-8000-000000000001',
                                                                                                        '10000000-0000-4000-8000-000000000001',
                                                                                                        1,
                                                                                                        CURRENT_TIMESTAMP + INTERVAL '1' DAY,
                                                                                                        CURRENT_TIMESTAMP + INTERVAL '2' DAY,
                                                                                                        'CONFIRMED'
                                                                                                    ),
                                                                                                    (
                                                                                                        '20000000-0000-4000-8000-000000000002',
                                                                                                        '00000000-0000-4000-8000-000000000002',
                                                                                                        '10000000-0000-4000-8000-000000000002',
                                                                                                        1,
                                                                                                        CURRENT_TIMESTAMP + INTERVAL '1' DAY,
                                                                                                        CURRENT_TIMESTAMP + INTERVAL '2' DAY,
                                                                                                        'CONFIRMED'
                                                                                                    );

INSERT INTO maintenance_window (id, equipment_id, starts_at, ends_at, reason) VALUES
    (
        '30000000-0000-4000-8000-000000000001',
        '10000000-0000-4000-8000-000000000201',
        CURRENT_TIMESTAMP + INTERVAL '1' DAY,
        CURRENT_TIMESTAMP + INTERVAL '2' DAY,
        'Scheduled inspection'
    );
