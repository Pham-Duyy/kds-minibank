-- Tim khach theo ten khong can go dau (SRS muc 5.13).
-- PostgreSQL tu tinh cot nay tu full_name, ke ca cho khach da co. Phai bo dau giong SearchText.java.
-- U+0300 - U+036F: cac dau tach roi sau NFD. U+0110, U+0111: chu D co gach, NFD khong tach duoc.
ALTER TABLE customer
    ADD COLUMN full_name_search TEXT NOT NULL GENERATED ALWAYS AS (
        lower(translate(regexp_replace(normalize(full_name, NFD), '[\u0300-\u036f]', '', 'g'),
                U&'\0110\0111', 'Dd'))
    ) STORED;
