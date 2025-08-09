-- Membuat database jika belum ada
CREATE DATABASE IF NOT EXISTS streaming_db;

-- Menggunakan database
\c streaming_db;

-- Membuat user untuk aplikasi jika belum ada
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'app_user') THEN
CREATE ROLE app_user WITH LOGIN PASSWORD 'app_password';
END IF;
END
$$;

-- Memberikan permission ke user
GRANT ALL PRIVILEGES ON DATABASE streaming_db TO app_user;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO app_user;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO app_user;

-- Membuat extension untuk UUID jika diperlukan
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Membuat index untuk performa query yang lebih baik
-- (Tabel akan dibuat oleh Hibernate, tapi kita bisa prepare index-nya)

-- Script untuk membuat sample data (optional)
-- INSERT INTO transactions (transaction_id, user_id, amount, currency, merchant, description, transaction_time, processed_time, status, risk_level, is_fraud_alert)
-- VALUES
-- ('TXN-SAMPLE-001', 'USER-001', 250000.00, 'IDR', 'Tokopedia', 'Sample transaction 1', NOW() - INTERVAL '1 hour', NOW(), 'PROCESSED', 'LOW', false),
-- ('TXN-SAMPLE-002', 'USER-002', 15000000.00, 'IDR', 'Shopee', 'High value transaction', NOW() - INTERVAL '30 minutes', NOW(), 'FRAUD_DETECTED', 'HIGH', true);

-- Membuat view untuk reporting
CREATE OR REPLACE VIEW transaction_summary AS
SELECT
    DATE(transaction_time) as transaction_date,
    COUNT(*) as total_transactions,
    SUM(amount) as total_amount,
    COUNT(CASE WHEN status = 'PROCESSED' THEN 1 END) as processed_count,
    COUNT(CASE WHEN status = 'FRAUD_DETECTED' THEN 1 END) as fraud_count,
    COUNT(CASE WHEN status = 'FAILED' THEN 1 END) as failed_count,
    AVG(amount) as average_amount
FROM transactions
GROUP BY DATE(transaction_time)
ORDER BY transaction_date DESC;

-- Membuat view untuk user transaction stats
CREATE OR REPLACE VIEW user_transaction_stats AS
SELECT
    user_id,
    COUNT(*) as total_transactions,
    SUM(amount) as total_amount,
    MAX(amount) as max_amount,
    AVG(amount) as avg_amount,
    COUNT(CASE WHEN status = 'FRAUD_DETECTED' THEN 1 END) as fraud_alerts,
    MAX(transaction_time) as last_transaction_time
FROM transactions
GROUP BY user_id
ORDER BY total_amount DESC;