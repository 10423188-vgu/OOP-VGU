-- Clothing rental schema for PostgreSQL.
-- Each clothing_items row represents a clothing type/variant with a stock quantity.
-- Availability for a date range must be checked by the rental service in a transaction.

BEGIN;

CREATE TABLE IF NOT EXISTS users (
    user_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    phone VARCHAR(30),
    address TEXT,
    role VARCHAR(20) NOT NULL CHECK (role IN ('CUSTOMER', 'ADMIN')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS auth_sessions (
    session_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    access_token_hash CHAR(64) NOT NULL UNIQUE,
    refresh_token_hash CHAR(64) NOT NULL UNIQUE,
    access_expires_at TIMESTAMPTZ NOT NULL,
    refresh_expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_auth_sessions_user_id ON auth_sessions(user_id);
CREATE INDEX IF NOT EXISTS idx_auth_sessions_refresh_expires_at
    ON auth_sessions(refresh_expires_at);

CREATE TABLE IF NOT EXISTS auth_refresh_history (
    refresh_token_hash CHAR(64) PRIMARY KEY,
    session_id BIGINT NOT NULL REFERENCES auth_sessions(session_id) ON DELETE CASCADE,
    used_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_auth_refresh_history_session_id
    ON auth_refresh_history(session_id);

CREATE TABLE IF NOT EXISTS categories (
    category_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_name VARCHAR(120) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE IF NOT EXISTS clothing_items (
    clothing_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_id BIGINT NOT NULL REFERENCES categories(category_id),
    name VARCHAR(150) NOT NULL,
    size VARCHAR(30) NOT NULL,
    color VARCHAR(50) NOT NULL,
    rental_price NUMERIC(12, 2) NOT NULL CHECK (rental_price >= 0),
    stock_quantity INTEGER NOT NULL DEFAULT 1 CHECK (stock_quantity >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS discounts (
    discount_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    discount_code VARCHAR(50) NOT NULL UNIQUE,
    discount_percent NUMERIC(5, 2) NOT NULL
        CHECK (discount_percent >= 0 AND discount_percent <= 100),
    expiry_date DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS rental_orders (
    order_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES users(user_id),
    rental_date DATE NOT NULL,
    expected_return_date DATE NOT NULL,
    discount_id BIGINT REFERENCES discounts(discount_id),
    total_price NUMERIC(12, 2) NOT NULL CHECK (total_price >= 0),
    deposit_amount NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (deposit_amount >= 0),
    order_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (order_status IN ('PENDING', 'CONFIRMED', 'CANCELLED', 'COMPLETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (expected_return_date >= rental_date)
);

CREATE TABLE IF NOT EXISTS rental_items (
    rental_item_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES rental_orders(order_id),
    clothing_id BIGINT NOT NULL REFERENCES clothing_items(clothing_id),
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    rental_price NUMERIC(12, 2) NOT NULL CHECK (rental_price >= 0),
    UNIQUE (order_id, clothing_id)
);

CREATE TABLE IF NOT EXISTS payments (
    payment_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES rental_orders(order_id),
    amount NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    payment_date TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    payment_method VARCHAR(30) NOT NULL,
    payment_type VARCHAR(20) NOT NULL
        CHECK (payment_type IN ('RENTAL', 'DEPOSIT', 'DEPOSIT_REFUND', 'FEE')),
    payment_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED'))
);

CREATE TABLE IF NOT EXISTS return_records (
    return_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    rental_item_id BIGINT NOT NULL UNIQUE REFERENCES rental_items(rental_item_id),
    actual_return_date DATE NOT NULL,
    item_condition VARCHAR(20) NOT NULL
        CHECK (item_condition IN ('GOOD', 'DAMAGED', 'LOST')),
    late_fee NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (late_fee >= 0),
    damage_fee NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (damage_fee >= 0)
);

CREATE INDEX IF NOT EXISTS idx_clothing_items_category_id
    ON clothing_items(category_id);
CREATE INDEX IF NOT EXISTS idx_rental_orders_customer_id
    ON rental_orders(customer_id);
CREATE INDEX IF NOT EXISTS idx_rental_orders_dates
    ON rental_orders(rental_date, expected_return_date);
CREATE INDEX IF NOT EXISTS idx_rental_items_clothing_id
    ON rental_items(clothing_id);
CREATE INDEX IF NOT EXISTS idx_payments_order_id
    ON payments(order_id);

COMMIT;
