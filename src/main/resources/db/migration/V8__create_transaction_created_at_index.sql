-- UC-20: thong ke giao dich theo ngay tren toan he thong, khong phai doc ca bang.
CREATE INDEX ix_account_transaction_created ON account_transaction (created_at);
