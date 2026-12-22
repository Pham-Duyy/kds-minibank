-- BR-11: so tai khoan 10 chu so, duy nhat. Rang buoc uk_account_account_number (V1) la lop chan cuoi.
CREATE SEQUENCE account_number_seq
    AS BIGINT
    START WITH 1000000001
    MINVALUE 1000000001
    MAXVALUE 9999999999
    NO CYCLE;
